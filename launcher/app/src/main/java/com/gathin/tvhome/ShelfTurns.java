package com.gathin.tvhome;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * Whose turn it is in For you. Apps renew what they share only every few hours, but share more than the row shows. So
 * at each turn the suggestions that have been on screen go behind the others of their app, the longest ago first.
 * Between turns the order stands still. A suggestion is remembered as a number made from its key, never by its title.
 */
final class ShelfTurns {
    /** How long the same suggestions stay at least; Home coming back after that brings the next ones. */
    static final long TURN_MS = 10 * 60_000;
    private static final int KEPT = 200;
    /** What has been on screen, the longest ago first. */
    private final LinkedHashSet<Integer> seen = new LinkedHashSet<>();
    /** The places in seen when this turn began. */
    private Map<Integer, Integer> behind = new HashMap<>();
    private long since;

    /** A new process starts with a new turn. */
    ShelfTurns(String saved, long now) {
        for (String number : saved.split(",")) {
            try { seen.add(Integer.parseInt(number)); } catch (NumberFormatException ignored) { }
        }
        next(now);
    }

    void shown(ShelfPicker.Item item) {
        int number = item.key().hashCode();
        seen.remove(number);
        seen.add(number);
        if (seen.size() > KEPT) seen.remove(seen.iterator().next());
    }

    boolean due(long now) { return now - since >= TURN_MS; }

    void next(long now) {
        since = now;
        behind = new HashMap<>();
        for (int number : seen) behind.put(number, behind.size());
    }

    /** Those not seen before this turn in their own order, then the others, the longest ago first. */
    List<ShelfPicker.Item> order(List<ShelfPicker.Item> items) {
        List<ShelfPicker.Item> out = new ArrayList<>(items);
        out.sort(Comparator.comparingInt(item -> behind.getOrDefault(item.key().hashCode(), -1)));
        return out;
    }

    String save() {
        StringBuilder out = new StringBuilder();
        for (int number : seen) out.append(out.length() == 0 ? "" : ",").append(number);
        return out.toString();
    }
}
