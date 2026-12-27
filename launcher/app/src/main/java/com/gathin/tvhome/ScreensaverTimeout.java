package com.gathin.tvhome;

/**
 * "Screensaver starts after" in Launcher settings: Android's own Settings.System.SCREEN_OFF_TIMEOUT, the value the
 * TV's "When to start" used to set before Google's ambient app (which owned that page) was disabled. The launcher
 * keeps no copy, so Android stays the single source of truth.
 */
final class ScreensaverTimeout {
    private static final long MINUTE = 60_000L;
    /** What Android stores for Never. */
    static final long NEVER = Integer.MAX_VALUE;
    /** The offered choices, in ms: 5, 10, 15 and 30 minutes, an hour, and Never. */
    static final long[] CHOICES = {5 * MINUTE, 10 * MINUTE, 15 * MINUTE, 30 * MINUTE, 60 * MINUTE, NEVER};

    private ScreensaverTimeout() {
    }

    /** The choice a stored value is, for the choice page's check mark; -1 for a value set elsewhere. */
    static int choice(long ms) {
        for (int i = 0; i < CHOICES.length; i++) if (CHOICES[i] == ms) return i;
        return -1;
    }

    static boolean never(long ms) {
        return ms >= NEVER;
    }

    /** Whole minutes, rounded, at least one: how a value set elsewhere (e.g. 2 min 30 s) is shown. */
    static long minutes(long ms) {
        return Math.max(1, Math.round(ms / (double) MINUTE));
    }
}
