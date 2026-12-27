package com.gathin.tvhome;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.util.LruCache;
import android.widget.ImageView;
import java.io.File;
import java.io.InputStream;
import java.net.URL;
import java.security.MessageDigest;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** Small image-only HTTPS cache. No trackers, account API or unbounded download/queue. */
final class ShelfImages {
    private static final int MAX_BYTES = 1024 * 1024;
    private final Context context;
    private final Handler main;
    private final File disk;
    private final boolean compact;
    private final LruCache<String, Bitmap> cache;
    private final int maxWidth, maxHeight, diskLimit;
    private static LruCache<String, Bitmap> cache(int bytes) { return new LruCache<String, Bitmap>(bytes) {
        @Override protected int sizeOf(String key, Bitmap value) { return value.getAllocationByteCount(); }
    }; }
    private final Set<String> pending = new HashSet<>();
    private final java.util.Map<String, java.util.List<java.lang.ref.WeakReference<ImageView>>> waiting = new java.util.HashMap<>();
    private final ThreadPoolExecutor workers;
    private int epoch;
    /** Run on the main thread after a picture arrives, so the For you hero can pick up its card's artwork. */
    private java.util.function.Consumer<String> loaded;
    ShelfImages(Context c, Handler handler) {
        this(c, handler, false);
    }
    ShelfImages(Context c, Handler handler, boolean compact) {
        context = c.getApplicationContext(); main = handler;
        this.compact = compact;
        maxWidth = compact ? 96 : 384; maxHeight = compact ? 96 : 216;
        // Thumbnails stay ARGB_8888: the hero stretches the focused one across the screen, where RGB_565's banding
        // shows in dark gradients. 2 MiB holds six 384x216 thumbnails; with 12 suggestions only the shown group
        // (at most 5) has to stay, and the rest come back from the 16 MiB disk cache. LruCache never passes it.
        cache = cache(compact ? 256 * 1024 : 2 * 1024 * 1024);
        diskLimit = (compact ? 2 : 16) * 1024 * 1024;
        disk = new File(c.getCacheDir(), compact ? "now-playing-art" : "for-you-thumbnails");
        int threads = compact ? 1 : 2;
        workers = new ThreadPoolExecutor(threads, threads, 15, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(6), new ThreadPoolExecutor.AbortPolicy());
        workers.allowCoreThreadTimeOut(true);
        try { workers.execute(() -> { synchronized (this) { CacheFiles.deletePartial(disk); } }); }
        catch (java.util.concurrent.RejectedExecutionException full) { }
    }
    /** For you was switched off: its thumbnails are not kept for a row that no longer shows. */
    void clearDisk() {
        try { workers.execute(() -> { synchronized (this) { CacheFiles.clear(disk); } }); }
        catch (java.util.concurrent.RejectedExecutionException full) { }
    }
    /** Told the cache key of each picture that arrives (see key). */
    void setOnLoaded(java.util.function.Consumer<String> value) { loaded = value; }
    /** The cache key of an item's picture. */
    static String key(ShelfPicker.Item item) { return item.owner + "\n" + item.image; }

    /** The item's picture if it is in memory now; null while it is still loading or was never fetched. */
    Bitmap cached(ShelfPicker.Item item) {
        return item.image.isEmpty() ? null : cache.get(key(item));
    }

    void load(ShelfPicker.Item item, ImageView view) {
        load(item.owner, item.image, view);
    }
    void load(String owner, String source, ImageView view) {
        String key = owner + "\n" + source;
        view.setTag(key);
        Bitmap known = cache.get(key);
        if (known != null) { display(view, known); return; }
        if (source.isEmpty()) return;
        java.util.List<java.lang.ref.WeakReference<ImageView>> targets = waiting.computeIfAbsent(key, k -> new java.util.ArrayList<>());
        targets.removeIf(reference -> reference.get() == null || reference.get() == view);
        targets.add(new java.lang.ref.WeakReference<>(view));
        if (!pending.add(key)) return;
        int requestEpoch = epoch;
        try { workers.execute(() -> {
            Bitmap result = null;
            try {
                byte[] bytes = bytes(source);
                String standard = bytes == null ? youTubeFallback(source) : null;
                if (standard != null) bytes = bytes(standard);
                if (bytes != null) {
                    BitmapFactory.Options bounds = new BitmapFactory.Options(); bounds.inJustDecodeBounds = true;
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.length, bounds);
                    if (bounds.outWidth > 0 && bounds.outHeight > 0 && bounds.outWidth <= 8192 && bounds.outHeight <= 8192) {
                        BitmapFactory.Options opts = new BitmapFactory.Options();
                        opts.inSampleSize = 1;
                        float ratio = Math.max(bounds.outWidth / (float) maxWidth, bounds.outHeight / (float) maxHeight);
                        while (opts.inSampleSize * 2 <= ratio) opts.inSampleSize *= 2;
                        result = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, opts);
                        if (result != null && (result.getWidth() > maxWidth || result.getHeight() > maxHeight)) {
                            float scale = Math.min(maxWidth / (float) result.getWidth(), maxHeight / (float) result.getHeight());
                            Bitmap scaled = Bitmap.createScaledBitmap(result, Math.max(1, Math.round(result.getWidth() * scale)),
                                    Math.max(1, Math.round(result.getHeight() * scale)), true);
                            if (scaled != result) result.recycle(); result = scaled;
                        }
                    }
                }
            } catch (Exception | OutOfMemoryError ignored) { }
            Bitmap finalResult = result;
            main.post(() -> {
                if (requestEpoch != epoch) return;
                pending.remove(key);
                java.util.List<java.lang.ref.WeakReference<ImageView>> views = waiting.remove(key);
                if (finalResult != null) {
                    cache.put(key, finalResult);
                    if (views != null) for (java.lang.ref.WeakReference<ImageView> reference : views) {
                        ImageView target = reference.get();
                        if (target != null && key.equals(target.getTag())) display(target, finalResult);
                    }
                    if (loaded != null) loaded.accept(key);
                }
            });
        }); } catch (java.util.concurrent.RejectedExecutionException full) { pending.remove(key); waiting.remove(key); }
    }
    /**
     * Home stopped: only the pictures under keys stay in memory (what is on screen), the rest come back from the disk
     * cache when wanted. A dropped one is freed half a second later unless inUse says something still draws it (null:
     * left to the garbage collector).
     */
    void keepOnly(java.util.Collection<String> keys, java.util.function.Predicate<Bitmap> inUse) {
        for (java.util.Map.Entry<String, Bitmap> kept : cache.snapshot().entrySet()) {
            if (keys.contains(kept.getKey())) continue;
            cache.remove(kept.getKey());
            Bitmap dropped = kept.getValue();
            if (inUse != null) main.postDelayed(() -> {
                if (!dropped.isRecycled() && !inUse.test(dropped) && !cache.snapshot().containsValue(dropped)) dropped.recycle();
            }, 500);
        }
    }
    void pause() { epoch++; workers.getQueue().clear(); pending.clear(); waiting.clear(); }
    void trim() { pause(); cache.evictAll(); }
    void close() { pause(); workers.shutdownNow(); cache.evictAll(); }

    /** A video's custom YouTube thumbnail, as published in its TV rows, is signed and sometimes already gone (404);
     *  every video still has the standard one. Null when source is not a YouTube thumbnail or already is that one. */
    static String youTubeFallback(String source) {
        java.util.regex.Matcher video = YOUTUBE_THUMBNAIL.matcher(source == null ? "" : source);
        if (!video.matches()) return null;
        String standard = "https://i.ytimg.com/vi/" + video.group(1) + "/hqdefault.jpg";
        return standard.equals(source) ? null : standard;
    }
    private static final java.util.regex.Pattern YOUTUBE_THUMBNAIL =
            java.util.regex.Pattern.compile("https://i\\.ytimg\\.com/vi/([A-Za-z0-9_-]{6,20})/[^/?#]+(?:[?#].*)?");

    private byte[] bytes(String source) throws Exception {
        if (compact && source.startsWith("content://")) {
            // Android enforces the provider's read permission; no file:// access or new grants.
            try (InputStream input = context.getContentResolver().openInputStream(android.net.Uri.parse(source))) {
                return input == null ? null : read(input);
            }
        }
        URL url = new URL(source);
        if (!allowed(url)) return null;
        disk.mkdirs();
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(source.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        StringBuilder name = new StringBuilder(); for (byte value : digest) name.append(String.format(java.util.Locale.ROOT, "%02x", value));
        File file = new File(disk, name.toString());
        if (file.isFile() && file.length() <= MAX_BYTES && System.currentTimeMillis() - file.lastModified() < TimeUnit.DAYS.toMillis(2))
            try (InputStream input = new java.io.FileInputStream(file)) { return read(input); }
        byte[] data = SafeHttps.get(source, "image/", MAX_BYTES);
        if (data == null) return null;
        synchronized (this) {
            File temporary = new File(disk, name + CacheFiles.PARTIAL);
            try (java.io.FileOutputStream output = new java.io.FileOutputStream(temporary)) { output.write(data); }
            if (!temporary.renameTo(file)) temporary.delete();
            CacheFiles.trim(disk, diskLimit);
        }
        return data;
    }
    private void display(ImageView view, Bitmap bitmap) {
        view.setScaleType(compact || bitmap.getWidth() < bitmap.getHeight() * 1.2f ? ImageView.ScaleType.FIT_CENTER : ImageView.ScaleType.CENTER_CROP);
        if (view.getDrawable() instanceof android.graphics.drawable.BitmapDrawable
                && ((android.graphics.drawable.BitmapDrawable) view.getDrawable()).getBitmap() == bitmap) return;
        view.setImageBitmap(bitmap);
    }
    static boolean allowed(URL url) { return SafeHttps.allowed(url); }
    private static byte[] read(InputStream input) throws Exception { return SafeHttps.read(input, MAX_BYTES); }
}
