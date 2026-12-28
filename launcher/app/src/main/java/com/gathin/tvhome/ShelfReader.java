package com.gathin.tvhome;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ResolveInfo;
import android.database.Cursor;
import android.net.Uri;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The one reader of Android's shared TV listings (public TvProvider fields only; no account API, private app data or
 * UI scraping). It discovers the sources and their categories (SourceCatalog) and the candidate suggestions in one
 * pass on For you's reader thread; ShelfPicker picks from them and ShelfSourcesDialog shows the choices.
 */
final class ShelfReader {
    static final String PREFS = "for_you", ENABLED = "enabled";
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE); }
    static boolean enabled(Context c) { return prefs(c).getBoolean(ENABLED, true); }
    /** Launcher settings: how many suggestions, how many cards at a time, and whether opened items come back. */
    static final String TOTAL = "total", PER_ROW = "per_row", RECENT_ON = "recently_opened";
    /** What has been on screen (ShelfTurns.save). */
    static final String SEEN = "seen";
    static int total(Context c) { return ShelfPicker.validTotal(prefs(c).getInt(TOTAL, ShelfPicker.DEFAULT_TOTAL)); }
    static int perRow(Context c) { return HomeGeometry.validPerRow(prefs(c).getInt(PER_ROW, 3)); }
    static boolean recentOn(Context c) { return prefs(c).getBoolean(RECENT_ON, true); }
    static String appName(Context c, String pkg) {
        try { return c.getPackageManager().getApplicationLabel(c.getPackageManager().getApplicationInfo(pkg, 0)).toString(); }
        catch (android.content.pm.PackageManager.NameNotFoundException missing) { return pkg; }
    }
    /** Each source's weight as saved in Sources: 0 off (every new app), 1 some, 2 more. */
    static Map<String, Integer> weights(Context c) {
        Map<String, Integer> out = new HashMap<>();
        for (Map.Entry<String, ?> entry : prefs(c).getAll().entrySet())
            if (entry.getKey().startsWith("weight_") && entry.getValue() instanceof Integer)
                out.put(entry.getKey().substring(7), Math.max(0, Math.min(2, (Integer) entry.getValue())));
        return out;
    }
    /** The names of the installed apps that are included, larger share first: "YouTube, Prime Video". */
    static String chosenApps(Context c) {
        Map<String, Integer> weights = weights(c);
        Map<String, Boolean> known = new HashMap<>();
        List<String> names = new ArrayList<>();
        for (String owner : ShelfPicker.sourceOrder(weights))
            if (weights.get(owner) > 0 && live(c, owner, known)) names.add(appName(c, owner));
        return String.join(", ", names);
    }
    /** The category ids an app has switched off in Sources (a copy, safe to change). */
    static Set<String> off(Context c, String owner) {
        return new HashSet<>(prefs(c).getStringSet(SourceCatalog.offKey(owner), new HashSet<>()));
    }
    static boolean categoryOn(Context c, String owner, String id) {
        return SourceCatalog.on(off(c, owner), id);
    }
    static void setCategory(Context c, String owner, String id, boolean on) {
        Set<String> off = off(c, owner);
        if (on) off.remove(id); else off.add(id);
        prefs(c).edit().putStringSet(SourceCatalog.offKey(owner), off).apply();
    }

    /**
     * Carries 3.1-for-you's choices over once: its unsaved default weights become saved ones, and the old single
     * "Videos to show" choice becomes that app's category switches, showing exactly what it showed. Needs that app's
     * channels (id to label), so it waits until they are seen. Afterwards nothing here names an app.
     */
    private static void migrate(Context c, Map<String, Map<String, String>> channels) {
        SharedPreferences p = prefs(c);
        if (!p.getBoolean(SourceCatalog.MIGRATED, false)) {
            SharedPreferences.Editor edit = p.edit();
            for (Map.Entry<String, Integer> legacy : SourceCatalog.legacyDefaults().entrySet())
                if (!p.contains("weight_" + legacy.getKey())) edit.putInt("weight_" + legacy.getKey(), legacy.getValue());
            edit.putBoolean(SourceCatalog.MIGRATED, true).apply();
        }
        Map<String, String> feedChannels = channels.get(SourceCatalog.LEGACY_FEED_OWNER);
        if (p.getBoolean(SourceCatalog.MIGRATED_FEED, false) || feedChannels == null || feedChannels.isEmpty()) return;
        Set<String> feedOff = SourceCatalog.legacyFeedOff(p.getString(SourceCatalog.LEGACY_FEED, "Recommended"), feedChannels);
        p.edit().putStringSet(SourceCatalog.offKey(SourceCatalog.LEGACY_FEED_OWNER), feedOff)
                .remove(SourceCatalog.LEGACY_FEED).putBoolean(SourceCatalog.MIGRATED_FEED, true).apply();
    }

    /** An installed, enabled app: a disabled or removed app's old channels stay in the provider and are skipped. */
    private static boolean live(Context c, String pkg, Map<String, Boolean> known) {
        return known.computeIfAbsent(pkg, k -> {
            try { return c.getPackageManager().getApplicationInfo(k, 0).enabled; }
            catch (android.content.pm.PackageManager.NameNotFoundException missing) { return false; }
        });
    }

    static final class Result {
        final List<ShelfPicker.Item> items, resume;
        final List<String> sources;
        final String error;
        /** Each source's categories as it publishes them, with how many valid items each shares now (zero included). */
        final Map<String, List<SourceCatalog.Category>> categories;
        Result(List<ShelfPicker.Item> items, List<ShelfPicker.Item> resume, String error) {
            this(items, resume, error, new LinkedHashMap<>());
        }
        Result(List<ShelfPicker.Item> items, List<ShelfPicker.Item> resume, String error,
               Map<String, List<SourceCatalog.Category>> categories) {
            this.items = items; this.resume = resume; this.error = error; this.categories = categories;
            Map<String, Integer> owners = new HashMap<>();
            for (String owner : categories.keySet()) owners.put(owner, 0);
            for (ShelfPicker.Item item : items) owners.put(item.owner, 0);
            for (ShelfPicker.Item item : resume) owners.put(item.owner, 0);
            sources = ShelfPicker.sourceOrder(owners);
        }
        List<SourceCatalog.Category> categories(String owner) {
            List<SourceCatalog.Category> list = categories.get(owner);
            return list == null ? new ArrayList<>() : list;
        }
    }

    /**
     * One pass over the shared TV listings: preview channels give each app its categories, programs are counted per
     * category and kept only when their category is on, and Watch Next programs form categories by kind. Bounded:
     * 100 channels, 500 programs, 100 Watch Next rows, 60 apps.
     */
    static Result read(Context context) {
        List<ShelfPicker.Item> items = new ArrayList<>(), resume = new ArrayList<>();
        Map<String, Long> ranks = new HashMap<>();
        Map<String, String> itemFeeds = new HashMap<>();
        Map<String, Boolean> known = new HashMap<>();
        Map<String, Set<String>> off = new HashMap<>();
        SourceCatalog.Discovery found = new SourceCatalog.Discovery(60);
        try {
            try (Cursor cursor = context.getContentResolver().query(Uri.parse("content://android.media.tv/channel"),
                    new String[] {"_id", "package_name", "display_name", "internal_provider_id", "type"}, null, null, null)) {
                int scanned = 0;
                if (cursor != null) while (cursor.moveToNext() && scanned++ < 100) {
                    String pkg = text(cursor, "package_name"), type = text(cursor, "type");
                    found.channel(text(cursor, "_id"), pkg, type, text(cursor, "display_name"), text(cursor, "internal_provider_id"),
                            SourceCatalog.PREVIEW_CHANNEL.equals(type) && live(context, pkg, known));
                }
            }
            migrate(context, found.labels());
            String[] fields = {"package_name", "title", "intent_uri", "poster_art_uri", "poster_art_aspect_ratio", "channel_id", "type", "weight", "duration_millis"};
            try (Cursor cursor = context.getContentResolver().query(Uri.parse("content://android.media.tv/preview_program"), fields, null, null, null)) {
                int scanned = 0;
                if (cursor != null) while (cursor.moveToNext() && scanned++ < 500) {
                    String pkg = text(cursor, "package_name");
                    SourceCatalog.Discovery.Seen category = found.program(text(cursor, "channel_id"));
                    if (category == null) continue;   // its channel is not a live preview channel
                    int type = SourceCatalog.number(text(cursor, "type"), -1);
                    ShelfPicker.Item item = new ShelfPicker.Item(pkg, text(cursor, "title"), text(cursor, "intent_uri"),
                            text(cursor, "poster_art_uri"), SourceCatalog.reason(category.label, found.categoriesOf(pkg), type),
                            SourceCatalog.square(SourceCatalog.number(text(cursor, "poster_art_aspect_ratio"), -1), type), 0,
                            SourceCatalog.number(text(cursor, "duration_millis"), 0));
                    if (target(context, item) == null) continue;
                    category.count++;
                    if (!on(context, pkg, category.id, off)) continue;
                    items.add(item); itemFeeds.put(item.key(), category.id);
                    long weight = 0; try { weight = Long.parseLong(text(cursor, "weight")); } catch (NumberFormatException ignored) { }
                    ranks.put(item.key(), weight);
                }
            }
            try (Cursor cursor = context.getContentResolver().query(Uri.parse("content://android.media.tv/watch_next_program"),
                    new String[] {"package_name", "title", "intent_uri", "poster_art_uri", "poster_art_aspect_ratio", "type",
                            "last_engagement_time_utc_millis", "watch_next_type", "duration_millis",
                            "last_playback_position_millis", "season_display_number", "episode_display_number"}, null, null, null)) {
                int scanned = 0;
                if (cursor != null) while (cursor.moveToNext() && scanned++ < 100) {
                    String pkg = text(cursor, "package_name");
                    int kind = SourceCatalog.number(text(cursor, "watch_next_type"), -1);
                    int type = SourceCatalog.number(text(cursor, "type"), -1);
                    long time = 0; try { time = Long.parseLong(text(cursor, "last_engagement_time_utc_millis")); } catch (NumberFormatException ignored) { }
                    String label = SourceCatalog.watchNextLabel(kind);
                    ShelfPicker.Item item = new ShelfPicker.Item(pkg, text(cursor, "title"), text(cursor, "intent_uri"),
                            text(cursor, "poster_art_uri"), label,
                            SourceCatalog.square(SourceCatalog.number(text(cursor, "poster_art_aspect_ratio"), -1), type), time,
                            SourceCatalog.number(text(cursor, "duration_millis"), 0),
                            SourceCatalog.progress(text(cursor, "season_display_number"), text(cursor, "episode_display_number"),
                                    SourceCatalog.number(text(cursor, "last_playback_position_millis"), 0),
                                    SourceCatalog.number(text(cursor, "duration_millis"), 0)));
                    if (target(context, item) == null) continue;
                    SourceCatalog.Discovery.Seen category = found.watchNext(pkg, kind, live(context, pkg, known));
                    if (category == null) continue;
                    category.count++;
                    if (!on(context, pkg, category.id, off)) continue;
                    // Continue watching is kept apart: one title takes the "recent" place, and select may add more to the mix.
                    if (kind == SourceCatalog.CONTINUE) resume.add(item);
                    else { items.add(item); itemFeeds.put(item.key(), category.id); ranks.put(item.key(), time); }
                }
            }
            // Rank within each published category; mix categories without comparing their weight scales.
            LinkedHashMap<String, List<ShelfPicker.Item>> feeds = new LinkedHashMap<>();
            for (ShelfPicker.Item item : items) feeds.computeIfAbsent(item.owner + "\n" + itemFeeds.get(item.key()), k -> new ArrayList<>()).add(item);
            for (List<ShelfPicker.Item> list : feeds.values()) list.sort((a, b) -> Long.compare(ranks.getOrDefault(b.key(), 0L), ranks.getOrDefault(a.key(), 0L)));
            items = new ArrayList<>();
            for (int position = 0; position < 500; position++) {
                boolean added = false;
                for (List<ShelfPicker.Item> list : feeds.values()) if (position < list.size()) { items.add(list.get(position)); added = true; }
                if (!added) break;
            }
            resume.sort((a, b) -> Long.compare(b.engagement, a.engagement));
            save(context, "cached", items);
            return new Result(items, resume, "", found.categories());
        } catch (RuntimeException denied) { return new Result(load(context, "cached"), resume, "Shared TV listings unavailable"); }
    }
    /** categoryOn, with each app's switched-off set read once per pass. */
    private static boolean on(Context c, String owner, String id, Map<String, Set<String>> off) {
        return SourceCatalog.on(off.computeIfAbsent(owner, k -> off(c, k)), id);
    }
    static Intent target(Context c, ShelfPicker.Item item) {
        if (item == null || !item.owner.matches("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+") || item.title.trim().isEmpty()
                || item.link.isEmpty() || item.link.length() > 8192) return null;
        try {
            Intent intent = Intent.parseUri(item.link, Intent.URI_INTENT_SCHEME);
            if (intent.getComponent() != null && !item.owner.equals(intent.getComponent().getPackageName())) return null;
            if (intent.getPackage() != null && !item.owner.equals(intent.getPackage())) return null;
            intent.setSelector(null); intent.setClipData(null); intent.setPackage(item.owner);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ResolveInfo activity = c.getPackageManager().resolveActivity(intent, 0);
            if (activity == null || activity.activityInfo == null || !activity.activityInfo.exported
                    || !activity.activityInfo.enabled || !activity.activityInfo.applicationInfo.enabled
                    || !item.owner.equals(activity.activityInfo.packageName)) return null;
            if (activity.activityInfo.permission != null && c.checkSelfPermission(activity.activityInfo.permission)
                    != android.content.pm.PackageManager.PERMISSION_GRANTED) return null;
            return intent;
        } catch (Exception invalid) { return null; }
    }
    static String text(Cursor c, String key) { int i = c.getColumnIndex(key); return i < 0 || c.isNull(i) ? "" : c.getString(i); }
    /** The last list read, for the moment before the first read of this process is done: opening an item checks it. */
    static Result lastKnown(Context c) { return new Result(load(c, "cached", false), new ArrayList<>(), ""); }
    static List<ShelfPicker.Item> load(Context c, String key) { return load(c, key, true); }
    private static List<ShelfPicker.Item> load(Context c, String key, boolean check) {
        List<ShelfPicker.Item> out = new ArrayList<>();
        try {
            JSONArray rows = new JSONArray(prefs(c).getString(key, "[]"));
            for (int i = 0; i < Math.min(150, rows.length()); i++) {
                JSONObject r = rows.getJSONObject(i);
                ShelfPicker.Item item = new ShelfPicker.Item(r.getString("owner"), r.getString("title"), r.getString("link"),
                        r.optString("image"), r.optString("reason"), r.optBoolean("square"), r.optLong("time"), r.optLong("length"));
                if (!check || target(c, item) != null) out.add(item);
            }
        } catch (Exception ignored) { }
        return out;
    }
    static void save(Context c, String key, List<ShelfPicker.Item> items) {
        JSONArray rows = new JSONArray();
        try { for (ShelfPicker.Item item : items.subList(0, Math.min(items.size(), 150))) {
            JSONObject r = new JSONObject(); r.put("owner", item.owner); r.put("title", item.title); r.put("link", item.link);
            r.put("image", item.image); r.put("reason", item.reason); r.put("square", item.square); r.put("time", item.engagement); r.put("length", item.length); rows.put(r);
        } prefs(c).edit().putString(key, rows.toString()).apply(); } catch (Exception ignored) { }
    }
    /** Unfinished titles keep their places, the last watched first; only the apps' other suggestions take turns. */
    static List<ShelfPicker.Item> select(Context c, Result result, ShelfTurns turns) {
        List<ShelfPicker.Item> recents = new ArrayList<>(), items = turns.order(result.items);
        Map<String, Integer> weights = weights(c);
        Set<String> hidden = prefs(c).getStringSet("hidden", new HashSet<>());
        if (recentOn(c)) {
            items = ShelfPicker.withUnfinished(items, result.resume, weights, hidden);
            recents.addAll(result.resume);
            for (ShelfPicker.Item item : load(c, "recent")) recents.add(item.reason("Recently opened"));
        }
        return ShelfPicker.pick(items, load(c, "pins"), recents, weights, hidden, total(c));
    }
}
