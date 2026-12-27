package com.gathin.tvhome;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * What Sources knows about the apps that share content with the TV, derived only from what they publish to Android's
 * TV provider; no app is named in this logic. An app is a source once it publishes a preview channel or a Watch Next
 * program. Its categories are its preview channels (named as the app names them) and the kinds of its Watch Next
 * programs. A new source starts off (weight 0); a category is on until switched off, so a channel an included app
 * adds later simply joins. Choices are kept by package and stable category id, also while an app is gone. Pure.
 */
final class SourceCatalog {
    /** TvContract.Channels.TYPE_PREVIEW: the channels whose programs can be suggested. Tuner channels are not sources. */
    static final String PREVIEW_CHANNEL = "TYPE_PREVIEW";
    /** TvContract.WatchNextPrograms.WATCH_NEXT_TYPE_CONTINUE: the one kind that fills the "recent" place. */
    static final int CONTINUE = 0;
    private static final String[] WATCH_NEXT = {"Continue watching", "Up next", "New", "Watchlist"};
    /** TvContract.PreviewPrograms TYPE_* labels, used for the line under a suggestion's title. */
    private static final String[] PROGRAM_TYPE = {"Movie", "Series", "Season", "Episode", "Clip", "Event", "Channel",
            "Track", "Album", "Artist", "Playlist", "Station", "Game"};
    private static final int CLIP = 4;
    private static final String[] WEIGHT_STATUS = {"Not included", "Show some", "Show more"};

    private SourceCatalog() {
    }

    /** One category of an app: a stable id for its saved switch, the label shown, and how much it shares now. */
    static final class Category {
        final String id, label;
        final int count;
        Category(String id, String label, int count) { this.id = id; this.label = label; this.count = count; }
    }

    /**
     * Builds the catalog from the provider's rows as they are read: channels first, then programs and Watch Next rows.
     * Counts every valid item per category, whether that category is on or not.
     */
    static final class Discovery {
        /** A category while it is counted. */
        static final class Seen {
            final String id, label;
            int count;
            Seen(String id, String label) { this.id = id; this.label = label; }
        }
        private final int maxApps;
        private final LinkedHashMap<String, LinkedHashMap<String, Seen>> apps = new LinkedHashMap<>();
        private final Map<String, Seen> channels = new HashMap<>();

        Discovery(int maxApps) { this.maxApps = maxApps; }

        /** A channel row; only live apps' preview channels become categories. */
        void channel(String rowId, String owner, String type, String name, String internalId, boolean live) {
            if (!PREVIEW_CHANNEL.equals(type) || !live || !room(owner)) return;
            LinkedHashMap<String, Seen> categories = apps.computeIfAbsent(owner, k -> new LinkedHashMap<>());
            String id = channelId(internalId, name, rowId);
            Seen seen = categories.get(id);
            if (seen == null) categories.put(id, seen = new Seen(id, channelLabel(name, categories.size())));
            channels.put(rowId, seen);
        }

        /** A preview program's category, by its channel row; null when that channel is not a live preview channel. */
        Seen program(String channelRowId) {
            return channels.get(channelRowId);
        }

        /** A Watch Next program's category, by kind; null when the app is not live or there is no room for it. */
        Seen watchNext(String owner, int kind, boolean live) {
            if (kind < 0 || !live || !room(owner)) return null;
            return apps.computeIfAbsent(owner, k -> new LinkedHashMap<>())
                    .computeIfAbsent(watchNextId(kind), k -> new Seen(k, watchNextLabel(kind)));
        }

        int categoriesOf(String owner) {
            LinkedHashMap<String, Seen> categories = apps.get(owner);
            return categories == null ? 0 : categories.size();
        }

        /** Each app's channels as id to label, for the one-time migration. */
        Map<String, Map<String, String>> labels() {
            Map<String, Map<String, String>> out = new HashMap<>();
            for (Map.Entry<String, LinkedHashMap<String, Seen>> app : apps.entrySet()) {
                Map<String, String> byId = new LinkedHashMap<>();
                for (Seen seen : app.getValue().values()) byId.put(seen.id, seen.label);
                out.put(app.getKey(), byId);
            }
            return out;
        }

        Map<String, List<Category>> categories() {
            Map<String, List<Category>> out = new LinkedHashMap<>();
            for (Map.Entry<String, LinkedHashMap<String, Seen>> app : apps.entrySet()) {
                List<Category> list = new ArrayList<>();
                for (Seen seen : app.getValue().values()) list.add(new Category(seen.id, seen.label, seen.count));
                out.put(app.getKey(), list);
            }
            return out;
        }

        private boolean room(String owner) {
            return apps.containsKey(owner) || apps.size() < maxApps;
        }
    }

    // ---- categories --------------------------------------------------------------------------------

    /**
     * A channel's id: the app's own internal id for it when it set one (stable across reinstalls), else its name,
     * else the provider's row id as a last resort.
     */
    static String channelId(String internalId, String name, String rowId) {
        if (internalId != null && !internalId.isEmpty()) return "ch:" + internalId;
        if (name != null && !name.trim().isEmpty()) return "ch:" + name.trim();
        return "ch:#" + rowId;
    }

    /** An unnamed channel is labelled by its place among the app's channels. */
    static String channelLabel(String name, int index) {
        return name != null && !name.trim().isEmpty() ? name.trim() : "Row " + (index + 1);
    }

    static String watchNextId(int kind) {
        return "wn:" + kind;
    }

    static String watchNextLabel(int kind) {
        return kind >= 0 && kind < WATCH_NEXT.length ? WATCH_NEXT[kind] : "Watch next";
    }

    static boolean on(Set<String> off, String id) {
        return id == null || id.isEmpty() || !off.contains(id);
    }

    /** Preference key of the category ids an app has switched off. */
    static String offKey(String owner) {
        return "categories_off_" + owner;
    }

    // ---- items -------------------------------------------------------------------------------------

    /** Square art (TvContract ASPECT_RATIO_1_1, or music-like programs) shows at its own size in the hero. */
    static boolean square(int aspectRatio, int type) {
        return aspectRatio == 3 || (type >= 7 && type <= 11);
    }

    /**
     * The line under a title: the category when the app has several, else the program's kind, else Recommended. Clip
     * says nothing: it is what apps publish when they do not say (Prime Video files films and live matches under it).
     */
    static String reason(String categoryLabel, int categoriesInApp, int type) {
        if (categoriesInApp > 1 && categoryLabel != null && !categoryLabel.isEmpty()) return categoryLabel;
        return type >= 0 && type != CLIP && type < PROGRAM_TYPE.length ? PROGRAM_TYPE[type] : "Recommended";
    }

    /** A running time as "12 min" or "1 h 5 min"; empty under a minute or when unknown. */
    static String length(long ms) {
        long minutes = ms / 60_000;
        if (minutes <= 0) return "";
        if (minutes < 60) return minutes + " min";
        return minutes / 60 + " h" + (minutes % 60 == 0 ? "" : " " + minutes % 60 + " min");
    }

    /** Where an unfinished item stands: "S7 E3 · 47 min left"; what is unknown is left out, "" when all of it is. */
    static String progress(String season, String episode, long position, long duration) {
        String number = (number(season, 0) > 0 ? "S" + number(season, 0) + " " : "") + (number(episode, 0) > 0 ? "E" + number(episode, 0) : "");
        String left = position > 0 && position < duration ? length(duration - position) : length(duration);
        if (position > 0 && position < duration && !left.isEmpty()) left += " left";
        return number.trim() + (number.isEmpty() || left.isEmpty() ? "" : " · ") + left;
    }

    static int number(String value, int fallback) {
        try { return Integer.parseInt(value); } catch (NumberFormatException none) { return fallback; }
    }

    // ---- Sources' words ----------------------------------------------------------------------------

    /** An app's value in Sources, e.g. "Show some · 3 of 5 categories". */
    static String summary(int weight, int on, int total, int items) {
        String status = WEIGHT_STATUS[Math.max(0, Math.min(2, weight))];
        if (weight == 0) return status;
        if (items == 0) return status + " · Nothing shared right now";
        if (total <= 1) return status;
        return status + " · " + (on == total ? "all " + total + " categories" : on + " of " + total + " categories");
    }

    /** A category's detail line: how much it shares now. */
    static String items(int count) {
        return count == 0 ? "Nothing shared right now" : count == 1 ? "1 item now" : count + " items now";
    }

    // ---- one-time migration of choices saved by 3.1-for-you ------------------------------------------

    /** Markers: the default weights, then the old feed choice, have been carried over (each once). */
    static final String MIGRATED = "sources_v2", MIGRATED_FEED = "sources_v2_feed";
    /** The old single "Videos to show" choice, which only one app had. */
    static final String LEGACY_FEED = "youtube_feed", LEGACY_FEED_OWNER = "com.google.android.youtube.tv";

    /**
     * The weights 3.1-for-you applied without saving them; written once as saved choices so nothing changes for the
     * owner, after which every app, these included, is generic and starts off when first found.
     */
    static Map<String, Integer> legacyDefaults() {
        Map<String, Integer> out = new LinkedHashMap<>();
        out.put(LEGACY_FEED_OWNER, 2);
        out.put("com.amazon.amazonvideo.livingroom", 1);
        out.put("com.spotify.tv.android", 1);
        return Collections.unmodifiableMap(out);
    }

    /** The old feed rule: the one chosen feed, matched against a channel's name. */
    static boolean legacyFeedMatch(String feed, String channelName) {
        String name = channelName == null ? "" : channelName.toLowerCase(Locale.ROOT);
        String wanted = feed == null || feed.isEmpty() ? "Recommended" : feed;
        return name.contains(wanted.equals("Recommended") ? "recommend"
                : wanted.equals("Free movies") ? "free movie" : wanted.toLowerCase(Locale.ROOT));
    }

    /** The switched-off ids that keep exactly what the old single feed choice showed. channels: id to label. */
    static Set<String> legacyFeedOff(String feed, Map<String, String> channels) {
        Set<String> off = new LinkedHashSet<>();
        for (Map.Entry<String, String> channel : channels.entrySet())
            if (!legacyFeedMatch(feed, channel.getValue())) off.add(channel.getKey());
        return off;
    }
}
