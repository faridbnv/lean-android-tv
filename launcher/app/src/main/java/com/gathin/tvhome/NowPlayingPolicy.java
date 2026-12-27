package com.gathin.tvhome;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Pure selection/access/control policy, shared by the live reader and JVM tests. */
final class NowPlayingPolicy {
    static final long PAUSED_MS = 180_000L;
    private final Set<Object> seen = new HashSet<>();
    private final Map<Object, Long> paused = new HashMap<>();

    int rank(Object token, int state, String title, long updated, long now) {
        if (title == null || title.trim().isEmpty()) return 0;
        if (state == 3 || state == 6) { // PlaybackState: PLAYING, BUFFERING
            seen.add(token);
            paused.remove(token);
            return 2;
        }
        if (state != 2 || !seen.contains(token)) {
            forget(token);
            return 0;
        }
        if (!paused.containsKey(token)) paused.put(token, updated > 0 && updated <= now ? updated : now);
        return remaining(token, now) > 0 ? 1 : 0;
    }

    long remaining(Object token, long now) {
        Long since = paused.get(token);
        return since == null ? 0 : Math.max(0, PAUSED_MS - (now - since));
    }

    void retain(Set<?> live) {
        seen.retainAll(live);
        paused.keySet().retainAll(live);
    }

    void forget(Object token) {
        seen.remove(token);
        paused.remove(token);
    }

    static boolean allowed(String setting, String pkg, String cls) {
        if (setting == null) return false;
        for (String value : setting.split(":")) {
            String[] parts = value.split("/", -1);
            if (parts.length != 2 || !pkg.equals(parts[0])) continue;
            String name = parts[1].startsWith(".") ? parts[0] + parts[1] : parts[1];
            if (cls.equals(name)) return true;
        }
        return false;
    }

    static boolean canToggle(boolean playing, long actions) {
        return (actions & (playing ? 2L | 512L : 4L | 512L)) != 0;
    }

    /** Prefer track navigation; otherwise use the player's standard rewind/forward action. */
    static int sideAction(long actions, boolean next) {
        long skip = next ? 32L : 16L, seek = next ? 64L : 8L;
        return (actions & skip) != 0 ? 1 : (actions & seek) != 0 ? 2 : 0;
    }

    static int[] artSize(int width, int height) {
        return artSize(width, height, 96);
    }

    /** The cover scaled to fit within max px (never enlarged): 96 for Home's capsule and panel, more for the screensaver. */
    static int[] artSize(int width, int height, int max) {
        if (width <= 0 || height <= 0) return new int[] {1, 1};
        float scale = Math.min(1f, max / (float) Math.max(width, height));
        return new int[] {Math.max(1, Math.round(width * scale)), Math.max(1, Math.round(height * scale))};
    }
}
