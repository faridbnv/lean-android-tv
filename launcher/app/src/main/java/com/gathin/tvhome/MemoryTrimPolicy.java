package com.gathin.tvhome;

import android.content.ComponentCallbacks2;

/** Memory that affects the picture is released only when Home is not on screen, and only as much as the need asks for. */
final class MemoryTrimPolicy {
    /** PICTURES: For you's pictures, back from the disk cache in a moment. EVERYTHING: the tiles too, a full rebuild. */
    enum Release { NOTHING, PICTURES, EVERYTHING }

    private MemoryTrimPolicy() {
    }

    /**
     * RUNNING_LOW and RUNNING_CRITICAL count how few cached apps are left, not free memory. TCL's guard keeps killing
     * cached apps, so on a TCL (Android 11) they arrive with 500 MB free: dropping the tiles then made every return from an app a
     * rebuild. They count only when memory really is tight, and never cost the tiles.
     */
    static Release release(int level, boolean homeStarted, boolean tight) {
        if (homeStarted) return Release.NOTHING;
        if (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) return Release.EVERYTHING;
        boolean running = level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW
                || level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL;
        return running && tight ? Release.PICTURES : Release.NOTHING;
    }

    /** Under an eighth of the memory free: 256 MB of a TCL's 2 GB, just before TCL's guard starts killing at 240 MB. */
    static boolean tight(long available, long total, boolean low) {
        return low || available < total / 8;
    }
}
