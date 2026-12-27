package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The screensaver's backgrounds: Wikimedia Commons' Picture of the Day, landscape ones only, kept on the TV so the
 * screensaver also works offline. Each day is one feed request (only the date is sent) and one 1280px image.
 * At most 20 photos (about 10 MB) are kept; at most 5 days are fetched per screensaver start.
 */
final class DailyPhotos {
    static final int KEEP = 20, DAYS_PER_RUN = 5, WIDTH = 1280;
    /** Only pictures at least this much wider than tall fill a 16:9 screen without losing their subject. */
    static final double LANDSCAPE = 1.3;
    private static final int FEED_MAX = 1024 * 1024, PHOTO_MAX = 2 * 1024 * 1024;
    /** Back-filling waits half an hour between runs; a full cache only checks for a new day twice a day. */
    private static final long RETRY_MS = 30 * 60_000L, DAY_CHECK_MS = 12 * 60 * 60_000L;
    private static final int LOOK_BACK_DAYS = 60;
    private static final Pattern THUMB_WIDTH = Pattern.compile("/\\d+px-([^/]+)$");

    static final class Photo {
        final String date, url, title, artist, license;

        Photo(String date, String url, String title, String artist, String license) {
            this.date = date;
            this.url = url;
            this.title = title;
            this.artist = artist;
            this.license = license;
        }
    }

    private DailyPhotos() {
    }

    static String feedUrl(LocalDate day) {
        return String.format(Locale.ROOT, "https://api.wikimedia.org/feed/v1/wikipedia/en/featured/%04d/%02d/%02d",
                day.getYear(), day.getMonthValue(), day.getDayOfMonth());
    }

    /** The day's picture, or null when it is missing, not landscape, or smaller than the rendition. */
    static Photo parse(String date, String json) {
        try {
            JSONObject image = new JSONObject(json).optJSONObject("image");
            if (image == null) return null;
            JSONObject original = image.optJSONObject("image"), thumbnail = image.optJSONObject("thumbnail");
            if (original == null || thumbnail == null) return null;
            int width = original.optInt("width"), height = original.optInt("height");
            if (height <= 0 || width < WIDTH || (double) width / height < LANDSCAPE) return null;
            String url = rendition(thumbnail.optString("source"), WIDTH);
            if (url == null) return null;
            JSONObject artist = image.optJSONObject("artist"), license = image.optJSONObject("license");
            return new Photo(date, url, title(image.optString("title")),
                    artist == null ? "" : clean(artist.optString("text")),
                    license == null ? "" : clean(license.optString("type")));
        } catch (Exception e) {
            return null;
        }
    }

    /** The thumbnail's address at px wide, without its tracking query; null if it is not a sized thumbnail. */
    static String rendition(String thumbnail, int px) {
        if (thumbnail == null) return null;
        int query = thumbnail.indexOf('?');
        String bare = query < 0 ? thumbnail : thumbnail.substring(0, query);
        Matcher sized = THUMB_WIDTH.matcher(bare);
        if (!bare.startsWith("https://") || !sized.find()) return null;
        return bare.substring(0, sized.start()) + "/" + px + "px-" + sized.group(1);
    }

    /** "File:Moraine_Lake.jpg" as "Moraine Lake", at most 60 characters. */
    static String title(String file) {
        String name = file == null ? "" : file.replaceFirst("^File:", "");
        int dot = name.lastIndexOf('.');
        if (dot > 0) name = name.substring(0, dot);
        name = clean(name.replace('_', ' '));
        return name.length() > 60 ? name.substring(0, 59).trim() + "…" : name;
    }

    /** The attribution the licences ask for: "Title · Artist · CC BY-SA 4.0 · Wikimedia Commons". */
    static String credit(String title, String artist, String license) {
        StringBuilder line = new StringBuilder();
        for (String part : new String[] {title, artist, license}) {
            if (part == null || part.trim().isEmpty()) continue;
            line.append(part.trim()).append(" · ");
        }
        return line.append("Wikimedia Commons").toString();
    }

    /** The dates past the newest keep, oldest last: the ones to delete. */
    static List<String> overflow(List<String> dates, int keep) {
        List<String> newestFirst = new ArrayList<>(dates);
        newestFirst.sort(Collections.reverseOrder());   // ISO dates sort as text
        return newestFirst.size() <= keep ? new ArrayList<>() : new ArrayList<>(newestFirst.subList(keep, newestFirst.size()));
    }

    private static String clean(String text) {
        return text == null ? "" : text.replaceAll("<[^>]*>", "").replaceAll("\\s+", " ").trim();
    }

    // ---- on the TV --------------------------------------------------------------------------------

    /** In the cache dir: the photos can always be fetched again, so Android may reclaim them when storage runs low. */
    static File dir(Context context) {
        return new File(context.getCacheDir(), "dream-photos");
    }

    /** Never more than this on disk, whatever size the days' photos come in. */
    static final long MAX_BYTES = 16L * 1024 * 1024;

    /**
     * Leaves only whole, credited photos within the caps: drops half-written downloads, a photo without its credit or
     * a credit without its photo (the license needs both), then the oldest days beyond MAX_BYTES. Also removes the
     * folder 3.2-concept-b.4 kept under files/, outside the cache.
     */
    static void tidy(Context context) {
        CacheFiles.clear(new File(context.getFilesDir(), "dream-photos"));
        File dir = dir(context);
        CacheFiles.deletePartial(dir);
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File file : files) {
            String name = file.getName();
            String pair = name.endsWith(".jpg") ? name.replaceFirst("\\.jpg$", ".json")
                    : name.endsWith(".json") ? name.replaceFirst("\\.json$", ".jpg") : null;
            if (pair == null || !new File(dir, pair).isFile()) file.delete();
        }
        List<File> newestFirst = photos(context);
        long size = 0;
        for (File photo : newestFirst) size += photo.length() + new File(photo.getPath().replaceFirst("\\.jpg$", ".json")).length();
        for (int i = newestFirst.size() - 1; i > 0 && size > MAX_BYTES; i--) {
            File photo = newestFirst.get(i), meta = new File(photo.getPath().replaceFirst("\\.jpg$", ".json"));
            size -= photo.length() + meta.length();
            photo.delete();
            meta.delete();
        }
    }

    /** The cached photos, newest first. */
    static List<File> photos(Context context) {
        File[] files = dir(context).listFiles((d, name) -> name.endsWith(".jpg"));
        if (files == null) return new ArrayList<>();
        Arrays.sort(files, (a, b) -> b.getName().compareTo(a.getName()));
        return new ArrayList<>(Arrays.asList(files));
    }

    /** The credit line stored beside a photo, or "" when it is missing. */
    static String creditFor(File photo) {
        try {
            File meta = new File(photo.getPath().replaceFirst("\\.jpg$", ".json"));
            JSONObject json = new JSONObject(new String(java.nio.file.Files.readAllBytes(meta.toPath()), StandardCharsets.UTF_8));
            return credit(json.optString("title"), json.optString("artist"), json.optString("license"));
        } catch (Exception e) {
            return "";
        }
    }

    /**
     * Fetches what is missing, newest day first: today, then earlier days until 20 are kept. Stops at the first
     * network failure (offline), after DAYS_PER_RUN days, or when nothing is due. Off the main thread only.
     */
    static void refresh(Context context, LocalDate today, long now) {
        tidy(context);
        SharedPreferences prefs = context.getSharedPreferences("dream_photos", Context.MODE_PRIVATE);
        List<File> have = photos(context);
        long last = prefs.getLong("last_run", 0);
        long wait = have.size() >= KEEP ? DAY_CHECK_MS : RETRY_MS;
        // An empty cache (first run, or Android reclaimed it under low storage) fetches now, whatever the timer says.
        if (!have.isEmpty() && now - last < wait && last <= now) return;
        prefs.edit().putLong("last_run", now).apply();
        // Days with no usable photo (portrait, video) are not asked for again. Downloaded days are never listed here:
        // the cache can be emptied (by Android under low storage, or the 3.2-concept-b.5 move) and must refill.
        // The old "tried" key also held downloaded days, which left an emptied cache empty for good; it is dropped.
        Set<String> tried = new HashSet<>(prefs.getStringSet("unusable", new HashSet<>()));
        Set<String> cached = new HashSet<>();
        for (File file : have) cached.add(file.getName().replace(".jpg", ""));
        File dir = dir(context);
        dir.mkdirs();
        int requests = 0;
        for (int back = 0; back < LOOK_BACK_DAYS && requests < DAYS_PER_RUN; back++) {
            String date = today.minusDays(back).toString();
            if (cached.contains(date) || tried.contains(date)) continue;
            if (cached.size() >= KEEP && back > 0) break;   // full: only a new day is worth a request
            requests++;
            try {
                byte[] feed = SafeHttps.get(feedUrl(today.minusDays(back)), "application/json", FEED_MAX);
                if (feed == null) break;   // offline or refused: try again next time, nothing marked
                Photo photo = parse(date, new String(feed, StandardCharsets.UTF_8));
                if (photo != null) {
                    byte[] jpeg = SafeHttps.get(photo.url, "image/", PHOTO_MAX);
                    if (jpeg == null) break;
                    write(new File(dir, date + ".json"), new JSONObject().put("title", photo.title)
                            .put("artist", photo.artist).put("license", photo.license).toString().getBytes(StandardCharsets.UTF_8));
                    write(new File(dir, date + ".jpg"), jpeg);
                    cached.add(date);
                } else {
                    tried.add(date);   // portrait or video: not asked for again
                }
            } catch (Exception offline) {
                break;
            }
        }
        for (String old : overflow(new ArrayList<>(cached), KEEP)) {
            new File(dir, old + ".jpg").delete();
            new File(dir, old + ".json").delete();
        }
        tidy(context);   // and back within MAX_BYTES after today's downloads
        String oldest = today.minusDays(LOOK_BACK_DAYS).toString();
        tried.removeIf(date -> date.compareTo(oldest) < 0);
        prefs.edit().putStringSet("unusable", tried).remove("tried").apply();
    }

    /** Written beside, then renamed: a screensaver stopped mid-download never leaves half a picture. */
    private static void write(File file, byte[] data) throws Exception {
        File temporary = new File(file.getPath() + CacheFiles.PARTIAL);
        try (FileOutputStream out = new FileOutputStream(temporary)) {
            out.write(data);
        }
        if (!temporary.renameTo(file)) {
            temporary.delete();
            throw new java.io.IOException("rename");
        }
    }
}
