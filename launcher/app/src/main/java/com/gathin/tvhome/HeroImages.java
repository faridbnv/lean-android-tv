package com.gathin.tvhome;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The focused suggestion's picture at up to 1280x720 for the full-screen hero; the cards keep ShelfImages' small
 * copies. Only one is wanted at a time, and only after focus has rested for DWELL_MS, so skimming across the row
 * downloads nothing. Downloads go to a capped folder in the cache dir (CacheFiles rules); two bitmaps are kept.
 * On a TCL the published art was 640x480 (YouTube), 512x288 (Google), 1920x1080 (Prime) and 640x640 (Spotify):
 * where the host offers a larger rendition at a known address, that is asked for first.
 * Pictures are decoded into one reused software buffer, get their scrims and wash there, and are then kept as hardware
 * bitmaps (GpuBitmaps): what the hero holds costs graphics memory only, never a second copy in the app's.
 */
final class HeroImages {
    interface Ready { void ready(ShelfPicker.Item item, Bitmap art); }

    static final int WIDTH = 1280, HEIGHT = 720;
    /** The box a suggestion's art fills on the stage (HeroScrim.compose); no larger picture is decoded for it. */
    private static final int ART_WIDTH = Math.round(WIDTH * HeroScrim.ART_W), ART_HEIGHT = Math.round(WIDTH * HeroScrim.ART_W * 9 / 16);
    private static final int DWELL_MS = 350, BUFFER_IDLE_MS = 20_000, MAX_BYTES = 2 * 1024 * 1024;
    private static final long DISK_BYTES = 12L * 1024 * 1024;
    private static final Pattern YOUTUBE = Pattern.compile("https://i\\.ytimg\\.com/vi/([A-Za-z0-9_-]{6,20})/[^/?#]+(?:[?#].*)?");
    private static final String GOOGLE = "https://lh3.googleusercontent.com/";

    private final Handler main;
    private final File disk;
    private final android.content.res.Resources resources;
    private final ThreadPoolExecutor worker = new ThreadPoolExecutor(1, 1, 15, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(1), new ThreadPoolExecutor.DiscardOldestPolicy());
    /** The last two sharp pictures (3.7 MB of graphics memory each), so stepping back and forth between neighbours is instant. */
    private final android.util.LruCache<String, Bitmap> recent = new android.util.LruCache<String, Bitmap>(8 * 1024 * 1024) {
        @Override protected int sizeOf(String key, Bitmap value) { return value.getByteCount(); }
        /**
         * A sharp picture leaving memory is freed at once unless it is on screen (then the garbage collector takes it
         * later): 3.7 MB of pixels otherwise waited for a collection that this small Java heap rarely needs.
         */
        @Override protected void entryRemoved(boolean evicted, String key, Bitmap old, Bitmap replacement) {
            if (old == replacement || showing.test(old)) return;
            main.postDelayed(() -> { if (!showing.test(old) && !old.isRecycled() && !holds(old)) old.recycle(); }, 500);
        }
    };
    /** Whether the hero shows a picture now; such a picture is never freed here. */
    private final java.util.function.Predicate<Bitmap> showing;
    private Runnable due;
    /** Home's background when it has nothing to suggest: the newest daily photo, decoded once per Home start. */
    private Bitmap background;
    private File backgroundFile;
    private String wanted;
    /**
     * The software picture every hero-size decode goes into (1280x720 ARGB, 3.7 MB), reused so each new picture does
     * not allocate and free 3.7 MB of native memory: the scrims and the wash are made in it, then the hardware copy is
     * kept. Worker thread only; let go of when Home stops, or after a while with nothing new to show (dropBuffer, set
     * from the main thread).
     */
    private Bitmap buffer;
    private volatile boolean dropBuffer;
    /** Not while a picture is on its way: the worker's queue holds one job, and this one would take its place. */
    private final Runnable idle = () -> { if (due == null) releaseBuffer(); };

    HeroImages(Context context, Handler main, java.util.function.Predicate<Bitmap> showing) {
        this.main = main;
        this.showing = showing;
        disk = new File(context.getCacheDir(), "hero-art");
        resources = context.getResources();
        worker.allowCoreThreadTimeOut(true);
        worker.execute(() -> { synchronized (this) { CacheFiles.deletePartial(disk); } });
    }

    private boolean holds(Bitmap bitmap) {
        for (Bitmap kept : recent.snapshot().values()) if (kept == bitmap) return true;
        return false;
    }

    /**
     * The screensaver's photo at hero size, with the hero's scrims painted in, for Home with nothing to suggest. Decoded
     * on this worker from the photo already on disk (Home never downloads); ready runs on the main thread, with null when
     * it cannot be read. One such bitmap is kept; the one it replaces is freed once it is off screen.
     */
    void background(File photo, java.util.function.Consumer<Bitmap> ready) {
        if (photo.equals(backgroundFile) && background != null && !background.isRecycled()) {
            ready.accept(background);
            return;
        }
        dropBuffer = false;
        main.removeCallbacks(idle);
        try {
            worker.execute(() -> {
                Bitmap art = null;
                try {
                    art = decode(Files.readAllBytes(photo.toPath()), true);
                    if (art != null) art = finish(art, true);
                } catch (Exception | OutOfMemoryError unreadable) {
                    art = null;
                }
                releaseBufferIfAsked();
                final Bitmap picture = art;
                main.post(() -> {
                    Bitmap old = background;
                    background = picture;
                    backgroundFile = picture == null ? null : photo;
                    if (old != picture) free(old);
                    bufferRests();
                    ready.accept(picture);
                });
            });
        } catch (java.util.concurrent.RejectedExecutionException closed) {
            ready.accept(null);
        }
    }

    /** Frees a picture half a second after it leaves the screen, unless it is still shown or kept. */
    private void free(Bitmap bitmap) {
        if (bitmap == null) return;
        main.postDelayed(() -> {
            if (bitmap != background && !showing.test(bitmap) && !bitmap.isRecycled() && !holds(bitmap)) bitmap.recycle();
        }, 500);
    }

    /** The item's sharp picture if it is in memory now. */
    Bitmap sharp(ShelfPicker.Item item) {
        return item == null ? null : recent.get(item.key());
    }

    /** Whether the item's sharp picture was downloaded before: then it decodes in a moment, with no small one first. */
    boolean onDisk(ShelfPicker.Item item) {
        return item != null && !item.image.isEmpty() && file(item.image).isFile();
    }

    /**
     * Asks for the item's sharp picture. ready runs on the main thread, with null when there is none, as long as the
     * item is still the one wanted then. A picture already on disk is decoded at once; a new one only after the dwell.
     */
    void request(ShelfPicker.Item item, Ready ready) {
        String key = item == null || item.image.isEmpty() ? null : item.key();
        if (key != null && key.equals(wanted) && due != null) return;   // already waiting or downloading for it
        if (due != null) main.removeCallbacks(due);
        due = null;
        wanted = key;
        if (key == null) return;
        dropBuffer = false;
        due = () -> worker.execute(() -> {
            Bitmap art = fetch(item);
            releaseBufferIfAsked();
            main.post(() -> {
                if (!key.equals(wanted)) return;
                due = null;
                bufferRests();
                if (art != null) recent.put(key, art);
                ready.ready(item, art);
            });
        });
        main.postDelayed(due, onDisk(item) ? 0 : DWELL_MS);
    }

    private void bufferRests() {
        main.removeCallbacks(idle);
        main.postDelayed(idle, BUFFER_IDLE_MS);
    }

    /** Lets go of every kept picture, the decode buffer and anything queued (memory trim). */
    void trim() {
        cancel();
        recent.evictAll();
        Bitmap photo = background;
        background = null;
        backgroundFile = null;
        free(photo);
        releaseBuffer();
    }

    /**
     * Home stopped: only the picture the hero shows stays (in graphics memory), so coming back shows it at once with
     * nothing to decode or fade; the other kept pictures, the decode buffer and anything queued go.
     */
    void hide() {
        cancel();
        for (java.util.Map.Entry<String, Bitmap> kept : recent.snapshot().entrySet()) {
            if (!showing.test(kept.getValue())) recent.remove(kept.getKey());
        }
        if (background != null && !showing.test(background)) {
            Bitmap photo = background;
            background = null;
            backgroundFile = null;
            free(photo);
        }
        releaseBuffer();
    }

    private void cancel() {
        if (due != null) main.removeCallbacks(due);
        main.removeCallbacks(idle);
        due = null;
        wanted = null;
        worker.getQueue().clear();
    }

    /** The buffer goes on the worker, after any decode still running there; new work keeps it (dropBuffer false). */
    private void releaseBuffer() {
        dropBuffer = true;
        try { worker.execute(this::releaseBufferIfAsked); }
        catch (java.util.concurrent.RejectedExecutionException closed) { }
    }

    /** Worker thread only. */
    private void releaseBufferIfAsked() {
        if (!dropBuffer || buffer == null) return;
        buffer.recycle();
        buffer = null;
    }

    void close() {
        trim();
        worker.shutdownNow();
    }

    /** For you was switched off: no hero pictures are kept for it. */
    void clearDisk() {
        try { worker.execute(() -> { synchronized (this) { CacheFiles.clear(disk); } }); }
        catch (java.util.concurrent.RejectedExecutionException closed) { }
    }

    /** The addresses to try, best first: a host's known larger rendition, then the published one. */
    static List<String> candidates(String source) {
        List<String> out = new ArrayList<>();
        Matcher video = YOUTUBE.matcher(source == null ? "" : source);
        if (video.matches()) {
            String base = "https://i.ytimg.com/vi/" + video.group(1) + "/";
            out.add(base + "maxresdefault.jpg");   // 1280x720 for most videos; a clean 404 where there is none
            if (!out.contains(source)) out.add(source);
            String standard = base + "hqdefault.jpg";
            if (!out.contains(standard)) out.add(standard);
            return out;
        }
        if (source != null && source.startsWith(GOOGLE) && source.indexOf('?') < 0) {
            int path = source.lastIndexOf('/'), size = source.lastIndexOf('=');
            out.add((size > path ? source.substring(0, size) : source) + "=w" + WIDTH + "-h" + HEIGHT);
        }
        if (source != null && !source.isEmpty() && !out.contains(source)) out.add(source);
        return out;
    }

    /** From disk if it was fetched before, else the best rendition the host offers, saved under the published address. */
    private Bitmap fetch(ShelfPicker.Item item) {
        Bitmap art = load(item.image, item.square);
        if (art == null) return null;
        // Square art shows at its own size beside a wash; other art gets its stage now, off the main thread.
        if (item.square) return finish(art, false);
        try {
            Bitmap stage = buffer();
            HeroScrim.compose(art, stage);
            return finish(stage, false);
        } catch (OutOfMemoryError tight) {
            return null;   // the card's small picture stays
        } finally {
            art.recycle();
        }
    }

    /** The reused software picture at hero size, whatever was decoded into it last. Worker thread only. */
    private Bitmap buffer() {
        if (buffer == null || buffer.isRecycled()) buffer = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888);
        else buffer.reconfigure(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888);
        return buffer;
    }

    /**
     * A decoded picture made ready to show, on the worker: the scrims painted in, the wash (HeroArt) made from the
     * same software pixels the hero's would have been, then the hardware copy that is kept; the upload happens here,
     * so the crossfade never waits for it. Where the driver refuses a hardware copy the software picture is kept,
     * as before (a copy of the buffer, which is reused).
     */
    private Bitmap finish(Bitmap art, boolean scrim) {
        if (scrim) HeroScrim.bake(art);
        Bitmap wash = HeroArt.from(new android.graphics.drawable.BitmapDrawable(resources, art));
        Bitmap kept;
        if (art == buffer) {
            Bitmap gpu;
            try { gpu = art.copy(Bitmap.Config.HARDWARE, false); }
            catch (RuntimeException | OutOfMemoryError refused) { gpu = null; }
            kept = gpu != null ? gpu : art.copy(Bitmap.Config.ARGB_8888, true);
            if (kept == null) return null;
            kept.setDensity(Bitmap.DENSITY_NONE);
        } else {
            kept = GpuBitmaps.upload(art);
        }
        HeroArt.remember(kept, wash);
        kept.prepareToDraw();   // a software picture (no hardware copy) starts its upload before the crossfade
        return kept;
    }

    /** full: the whole hero box, into the reused buffer; else the stage's art box, into a bitmap of its own. */
    private Bitmap load(String source, boolean full) {
        File file = file(source);
        try {
            if (file.isFile() && file.length() <= MAX_BYTES) {
                file.setLastModified(System.currentTimeMillis());   // recently shown pictures stay longest under the cap
                Bitmap art = decode(Files.readAllBytes(file.toPath()), full);
                if (art != null) return art;
            }
        } catch (Exception | OutOfMemoryError unreadable) {
            file.delete();
        }
        for (String url : candidates(source)) {
            try {
                byte[] bytes = SafeHttps.get(url, "image/", MAX_BYTES);
                Bitmap art = bytes == null ? null : decode(bytes, full);
                if (art == null) continue;
                save(file, bytes);
                return art;
            } catch (Exception | OutOfMemoryError next) {
                // try the next rendition; offline ends the same way, with the card's small picture kept
            }
        }
        return null;
    }

    /** File names by address, so the main thread's onDisk check does not hash the address on every hero update. */
    private final java.util.Map<String, File> files = java.util.Collections.synchronizedMap(
            new java.util.LinkedHashMap<String, File>(16, 0.75f, true) {
                @Override protected boolean removeEldestEntry(java.util.Map.Entry<String, File> eldest) { return size() > 32; }
            });

    private File file(String source) {
        File known = files.get(source);
        if (known != null) return known;
        File made = hashed(source);
        files.put(source, made);
        return made;
    }

    private File hashed(String source) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(source.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder name = new StringBuilder();
            for (byte value : digest) name.append(String.format(java.util.Locale.ROOT, "%02x", value));
            return new File(disk, name.toString());
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private synchronized void save(File file, byte[] data) throws java.io.IOException {
        disk.mkdirs();
        File partial = new File(file.getPath() + CacheFiles.PARTIAL);
        try (FileOutputStream out = new FileOutputStream(partial)) { out.write(data); }
        if (!partial.renameTo(file)) partial.delete();
        CacheFiles.trim(disk, DISK_BYTES);
    }

    /**
     * Decoded straight to the hero's size: sampled by powers of two, then scaled while decoding, never larger. Into
     * the reused buffer when the result fits it (most art: 1280x720 or less); a larger one (a 4:3 picture covering the
     * box at 1280x960) gets a bitmap of its own, freed once its hardware copy is made. Art for a stage (full false) is
     * decoded to its smaller box, never into the buffer: the stage itself is painted there. Worker thread only.
     */
    private Bitmap decode(byte[] bytes, boolean full) {
        int boxW = full ? WIDTH : ART_WIDTH, boxH = full ? HEIGHT : ART_HEIGHT;
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(bytes, 0, bytes.length, bounds);
        int w = bounds.outWidth, h = bounds.outHeight;
        if (w <= 0 || h <= 0 || w > 8192 || h > 8192) return null;
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inMutable = true;   // the scrims are painted into it
        options.inSampleSize = WallpaperSize.sampleSize(w, h, boxW, boxH);
        int sampledW = w / options.inSampleSize, sampledH = h / options.inSampleSize;
        float cover = Math.max(boxW / (float) sampledW, boxH / (float) sampledH);
        if (cover < 1f) {
            options.inScaled = true;
            options.inDensity = sampledW;
            options.inTargetDensity = Math.max(1, Math.round(sampledW * cover));
        }
        int[] size = decodedSize(w, h);
        if (full && GpuBitmaps.fits(size[0], size[1], BUFFER_BYTES)) options.inBitmap = buffer();
        Bitmap art;
        try {
            art = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
        } catch (IllegalArgumentException doesNotFit) {   // the codec's size differed from the estimate: no reuse
            options.inBitmap = null;
            art = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
        }
        if (art != null) art.setDensity(Bitmap.DENSITY_NONE);   // the decode's density trick must not rescale it again
        return art;
    }

    /** What the buffer holds: one 1280x720 ARGB picture. */
    static final long BUFFER_BYTES = (long) WIDTH * HEIGHT * 4;

    /**
     * The size decode() gives a w x h picture: sampled (WallpaperSize.sampleSize; rounded up, as the JPEG decoder does), then scaled
     * down to cover 1280x720 when larger, rounded as BitmapFactory rounds. A wrong guess only costs the reuse: the
     * decode is then retried into a bitmap of its own.
     */
    static int[] decodedSize(int w, int h) {
        int sample = WallpaperSize.sampleSize(w, h, WIDTH, HEIGHT);
        int sampledW = (w + sample - 1) / sample, sampledH = (h + sample - 1) / sample;
        float cover = Math.max(WIDTH / (float) (w / sample), HEIGHT / (float) (h / sample));
        if (cover >= 1f) return new int[]{sampledW, sampledH};
        float scale = Math.max(1, Math.round((w / sample) * cover)) / (float) (w / sample);
        return new int[]{(int) (sampledW * scale + 0.5f), (int) (sampledH * scale + 0.5f)};
    }
}
