package com.gathin.tvhome;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Pure, bounded selection policy. Provider ranks are never compared across sources. */
final class ShelfPicker {
    /** The order sources are mixed and listed in: larger share first, then by package name. No app is special. */
    static List<String> sourceOrder(Map<String, Integer> weights) {
        List<String> out = new ArrayList<>(weights.keySet());
        out.sort((a, b) -> {
            int byWeight = Integer.compare(weights.getOrDefault(b, 0), weights.getOrDefault(a, 0));
            return byWeight != 0 ? byWeight : a.compareTo(b);
        });
        return out;
    }
    static final class Item {
        final String owner, title, link, image, reason;
        final boolean square;
        /** When it was last watched, and how long it runs; milliseconds, 0 when the app does not say. */
        final long engagement, length;
        /** Which episode and how much is left (SourceCatalog.progress), "" when unknown. Not saved: it goes stale. */
        final String progress;
        Item(String owner, String title, String link, String image, String reason, boolean square, long engagement) {
            this(owner, title, link, image, reason, square, engagement, 0);
        }
        Item(String owner, String title, String link, String image, String reason, boolean square, long engagement, long length) {
            this(owner, title, link, image, reason, square, engagement, length, "");
        }
        Item(String owner, String title, String link, String image, String reason, boolean square, long engagement, long length, String progress) {
            this.owner = owner; this.title = title; this.link = link; this.image = image;
            this.reason = reason; this.square = square; this.engagement = engagement; this.length = length; this.progress = progress;
        }
        String key() { return owner + "\n" + link; }
        Item reason(String value) { return new Item(owner, title, link, image, value, square, engagement, length, progress); }
        private boolean looksLike(Item other) {
            return key().equals(other.key()) && title.equals(other.title) && image.equals(other.image)
                    && reason.equals(other.reason) && square == other.square && length == other.length && progress.equals(other.progress);
        }
    }

    /** Whether two lists would look the same on screen from one position to another: then nothing there is redrawn. */
    static boolean same(List<Item> a, List<Item> b, int from, int to) {
        for (int i = from; i < to; i++) {
            Item x = i < a.size() ? a.get(i) : null, y = i < b.size() ? b.get(i) : null;
            if (x == null ? y != null : y == null || !x.looksLike(y)) return false;
        }
        return true;
    }

    /**
     * Where the row stands after its list changed: on the same item while that one is still in the group on screen,
     * else at the same place. follow goes after the item into another group too (the owner just pinned or hid one).
     */
    static int place(List<Item> next, String key, int index, int perRow, boolean follow) {
        for (int i = 0; i < next.size(); i++)
            if (next.get(i).key().equals(key) && (follow || i / perRow == index / perRow)) return i;
        return Math.max(0, Math.min(index, next.size() - 1));
    }

    /** How many suggestions the row holds (Launcher settings: 3, 6, 9 or 12). */
    static final int DEFAULT_TOTAL = 6;
    static int validTotal(int total) {
        return total == 3 || total == 6 || total == 9 || total == 12 ? total : DEFAULT_TOTAL;
    }

    static List<Item> pick(List<Item> candidates, List<Item> pins, List<Item> recent,
                           Map<String, Integer> weights, Set<String> hidden) {
        return pick(candidates, pins, recent, weights, hidden, DEFAULT_TOTAL);
    }

    /** Up to 2 pins, at most 1 recent entry, then the weighted mix fills the rest of total. */
    static List<Item> pick(List<Item> candidates, List<Item> pins, List<Item> recent,
                           Map<String, Integer> weights, Set<String> hidden, int total) {
        LinkedHashMap<String, Item> unique = new LinkedHashMap<>();
        for (Item item : candidates) if (allowed(item, weights, hidden)) unique.putIfAbsent(item.key(), item);
        List<Item> out = new ArrayList<>(); Set<String> used = new HashSet<>();
        for (Item item : pins) {
            if (out.size() == 2) break;
            if (allowed(item, weights, hidden) && used.add(item.key())) out.add(item.reason("Pinned"));
        }
        // A real shared resume record wins over a local opening record. Caller supplies that order.
        for (Item item : recent) if (allowed(item, weights, hidden) && used.add(item.key())) {
            out.add(item); break;
        }
        List<List<Item>> buckets = new ArrayList<>();
        List<String> sources = sourceOrder(weights);
        int[] quota = new int[sources.size()], count = new int[sources.size()];
        for (String source : sources) {
            List<Item> bucket = new ArrayList<>();
            for (Item item : unique.values()) if (source.equals(item.owner) && !used.contains(item.key())) bucket.add(item);
            buckets.add(bucket);
        }
        int remaining = total - out.size();
        // Largest-remainder allocation, repeated only if a sparse source leaves spare places.
        while (remaining > 0) {
            int totalWeight = 0;
            for (int i = 0; i < quota.length; i++) if (quota[i] < buckets.get(i).size()) totalWeight += weights.getOrDefault(sources.get(i), 0);
            if (totalWeight == 0) break;
            int round = remaining, assigned = 0;
            double[] fraction = new double[quota.length];
            Arrays.fill(fraction, -1);
            for (int i = 0; i < quota.length; i++) if (quota[i] < buckets.get(i).size()) {
                double share = (double) round * weights.getOrDefault(sources.get(i), 0) / totalWeight;
                int take = Math.min((int) share, buckets.get(i).size() - quota[i]);
                quota[i] += take; assigned += take; fraction[i] = share - (int) share;
            }
            remaining -= assigned;
            while (remaining > 0) {
                int best = -1;
                for (int i = 0; i < quota.length; i++) if (fraction[i] >= 0 && quota[i] < buckets.get(i).size()
                        && (best < 0 || fraction[i] > fraction[best])) best = i;
                if (best < 0) break;
                quota[best]++; remaining--; fraction[best] = -1;
            }
        }
        while (out.size() < total) {
            boolean added = false;
            for (int i = 0; i < quota.length && out.size() < total; i++) if (count[i] < quota[i]) {
                out.add(buckets.get(i).get(count[i]++)); added = true;
            }
            if (!added) break;
        }
        return out;
    }
    /** How many unfinished titles an app on "Show more" may have in the row, the one in the recent place included. */
    static final int UNFINISHED = 3;

    /**
     * An app on "Show more" offers its newest unfinished titles ahead of its other suggestions. They only fill its own
     * share of the mix, never another app's; pick drops the one that already has the recent place.
     */
    static List<Item> withUnfinished(List<Item> candidates, List<Item> resume, Map<String, Integer> weights, Set<String> hidden) {
        List<Item> out = new ArrayList<>(); Map<String, Integer> count = new HashMap<>();
        for (Item item : resume) if (allowed(item, weights, hidden) && weights.get(item.owner) > 1
                && count.merge(item.owner, 1, Integer::sum) <= UNFINISHED) out.add(item);
        out.addAll(candidates);
        return out;
    }
    private static boolean allowed(Item item, Map<String, Integer> weights, Set<String> hidden) {
        return item != null && !item.title.trim().isEmpty() && !item.link.isEmpty()
                && weights.getOrDefault(item.owner, 0) > 0 && !hidden.contains(item.key());
    }
}
