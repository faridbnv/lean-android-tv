package com.gathin.tvhome;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Outline;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.ImageView;
import android.widget.TextView;

import java.io.File;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * What the clock screensaver shows around the clock: a daily photo that crossfades every few minutes, the weather on
 * the last line of the clock's block (top left), the photo's credit (bottom left) and, while anything plays, Now
 * Playing as a card with the cover, title and artist (bottom right). None of it moves. No timer of its own:
 * ClockScene's once-a-minute tick drives it, and nothing runs once it is stopped.
 */
final class DreamExtras {
    /** A new photo every five minutes, faded over 1.2 s; there is no pan or zoom (constant redraws on this GPU). */
    private static final int PHOTO_MINUTES = 5, FADE_MS = 1200;

    private final Context context;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Random random = new Random();
    private final ImageView back, front;
    private final View scrim, weather, nowPlaying;
    private final ImageView weatherIcon, cover;
    private final TextView temperature, credit, title, artist;
    private final Runnable firstPhoto;
    private ExecutorService worker;
    /** One number per start: work finishing after a stop() must not touch the views. */
    private int generation;
    private Bitmap shown;
    private boolean photoShown, fetchingWeather;
    private int minutes;
    private final List<File> queue = new ArrayList<>();
    private String current = "";
    private NowPlaying player;
    private ShelfImages coverImages;

    /** firstPhoto runs once a photo covers the screen, so the scene can stop drawing its glow underneath. */
    DreamExtras(View root, Runnable firstPhoto) {
        context = root.getContext();
        this.firstPhoto = firstPhoto;
        back = root.findViewById(R.id.dreamPhotoBack);
        front = root.findViewById(R.id.dreamPhotoFront);
        scrim = root.findViewById(R.id.dreamScrim);
        weather = root.findViewById(R.id.dreamWeather);
        weatherIcon = root.findViewById(R.id.dreamWeatherIcon);
        temperature = root.findViewById(R.id.dreamTemperature);
        credit = root.findViewById(R.id.dreamCredit);
        nowPlaying = root.findViewById(R.id.dreamNowPlaying);
        cover = root.findViewById(R.id.dreamCover);
        title = root.findViewById(R.id.dreamTitle);
        artist = root.findViewById(R.id.dreamArtist);
        UiFont.apply(artist, R.string.font_regular);
        UiFont.apply(title, R.string.font_semibold);   // song titles are often Persian: Vazirmatn fallback
        // A bitmap alone has no overlapping parts: fading it needs no offscreen layer, even full screen.
        back.forceHasOverlappingRendering(false);
        front.forceHasOverlappingRendering(false);
        final float radius = 13 * context.getResources().getDisplayMetrics().density;   // the hero's square art
        cover.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius);
            }
        });
        cover.setClipToOutline(true);
        credit.setMaxWidth(context.getResources().getDisplayMetrics().widthPixels / 3);
    }

    boolean photoShown() {
        return photoShown;
    }

    void start(boolean photos) {
        int run = ++generation;
        worker = Executors.newSingleThreadExecutor();
        showWeather(Weather.load(context));
        refreshWeather(run);
        if (photos) {
            nextPhoto(run);   // whatever is cached now, before any network
            worker.execute(() -> {
                DailyPhotos.refresh(context, LocalDate.now(), System.currentTimeMillis());
                main.post(() -> { if (run == generation && !photoShown) nextPhoto(run); });
            });
        }
        if (NowPlaying.enabled(context)) {
            player = new NowPlaying(context, main, this::showTrack, 360);   // the card's cover at 168dp
            player.start();
        }
    }

    /** Called by the scene once a minute while it runs. */
    void minute(boolean photos) {
        int run = generation;
        if (photos && ++minutes >= PHOTO_MINUTES) {
            minutes = 0;
            nextPhoto(run);
        }
        long now = System.currentTimeMillis();
        Weather.Reading reading = Weather.load(context);
        if (!Weather.fresh(reading, now)) weather.setVisibility(View.GONE);
        if (Weather.due(reading, now)) refreshWeather(run);
    }

    void stop() {
        generation++;
        if (worker != null) worker.shutdownNow();
        worker = null;
        if (player != null) player.stop();
        player = null;
        if (coverImages != null) coverImages.close();
        coverImages = null;
        back.animate().cancel();
        front.animate().cancel();
        back.setImageDrawable(null);
        front.setImageDrawable(null);
        if (shown != null) shown.recycle();
        shown = null;
        photoShown = false;
        minutes = 0;
    }

    private void refreshWeather(int run) {
        if (fetchingWeather || worker == null || !Weather.due(Weather.load(context), System.currentTimeMillis())) return;
        fetchingWeather = true;
        worker.execute(() -> {
            Weather.Reading reading = Weather.fetch(context, System.currentTimeMillis());
            main.post(() -> {
                fetchingWeather = false;
                if (run == generation && reading != null) showWeather(reading);
            });
        });
    }

    private void showWeather(Weather.Reading reading) {
        if (!Weather.fresh(reading, System.currentTimeMillis())) {
            weather.setVisibility(View.GONE);
            return;
        }
        weatherIcon.setImageResource(Weather.icon(Weather.sky(reading.code), reading.day));
        temperature.setText(Weather.temperature(reading.celsius));
        weather.setContentDescription(Weather.temperature(reading.celsius));
        weather.setVisibility(View.VISIBLE);
    }

    /** Decodes the next photo of a shuffled round off the main thread, then fades it in over the current one. */
    private void nextPhoto(int run) {
        if (worker == null) return;
        if (queue.isEmpty()) {
            queue.addAll(DailyPhotos.photos(context));
            Collections.shuffle(queue, random);
            if (queue.size() > 1 && queue.get(0).getName().equals(current)) queue.add(queue.remove(0));
        }
        if (queue.isEmpty()) return;   // nothing cached yet: the glow stays
        File file = queue.remove(0);
        DisplayMetrics dm = context.getResources().getDisplayMetrics();
        int w = dm.widthPixels, h = dm.heightPixels;
        worker.execute(() -> {
            // Only drawn, so kept in graphics memory alone (GpuBitmaps); the upload happens here, not in the fade.
            Bitmap bitmap = GpuBitmaps.upload(decode(file, w, h));
            String line = DailyPhotos.creditFor(file);
            main.post(() -> {
                if (run != generation || bitmap == null) {
                    if (bitmap != null) bitmap.recycle();
                    return;
                }
                show(bitmap, line, file.getName());
            });
        });
    }

    private void show(Bitmap bitmap, String line, String name) {
        front.animate().cancel();   // a fade still running: its end action is skipped, the photo it brought is dropped
        current = name;
        front.setImageBitmap(bitmap);
        front.setAlpha(0f);
        boolean first = !photoShown;
        scrim.animate().alpha(1f).setDuration(FADE_MS).start();
        credit.animate().alpha(0f).setDuration(FADE_MS / 3).withEndAction(() -> {
            credit.setText(line);
            credit.setVisibility(line.isEmpty() ? View.GONE : View.VISIBLE);
            credit.animate().alpha(1f).setDuration(FADE_MS).start();
        }).start();
        front.animate().alpha(1f).setDuration(FADE_MS).withEndAction(() -> {
            // The new photo moves behind and the old one is released: at most two are ever held, briefly.
            Bitmap old = shown;
            back.setImageBitmap(bitmap);
            front.setImageDrawable(null);
            front.setAlpha(0f);
            shown = bitmap;
            if (old != null && old != bitmap) old.recycle();
        }).start();
        photoShown = true;
        if (first) firstPhoto.run();
    }

    private void showTrack(NowPlaying.Track track) {
        if (track == null || !track.playing || track.title.isEmpty()) {
            nowPlaying.setVisibility(View.GONE);
            return;
        }
        title.setText(track.title);
        artist.setText(track.artist);
        artist.setVisibility(track.artist.isEmpty() ? View.GONE : View.VISIBLE);
        if (track.art != null) {
            cover.setImageBitmap(track.art);
        } else if (!track.artUri.isEmpty()) {
            if (coverImages == null) coverImages = new ShelfImages(context, main, true);
            coverImages.load(track.controller.getPackageName(), track.artUri, cover);
        } else {
            cover.setImageResource(R.drawable.ic_np_music);
        }
        nowPlaying.setVisibility(View.VISIBLE);
    }

    /**
     * Screen-sized RGB_565, like ClockScene's wallpaper: 4 MB at 1080p; never the 1280px file's full ARGB. The hardware
     * copy keeps RGB_565, so the photo looks exactly as before.
     */
    private static Bitmap decode(File file, int screenW, int screenH) {
        try {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getPath(), options);
            if (options.outWidth <= 0 || options.outHeight <= 0) return null;
            options.inJustDecodeBounds = false;
            options.inSampleSize = WallpaperSize.sampleSize(options.outWidth, options.outHeight, screenW, screenH);
            options.inPreferredConfig = Bitmap.Config.RGB_565;
            return BitmapFactory.decodeFile(file.getPath(), options);
        } catch (Exception | OutOfMemoryError failure) {
            return null;
        }
    }
}
