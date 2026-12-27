package com.gathin.tvhome;

/**
 * Notices an app being opened, left for Home and opened again within seconds: what people do when it hangs. The second
 * quick return in a row names the app, so Home can say how to restart it. Pure.
 */
final class QuickReturns {
    private static final long QUICK_MS = 20_000;
    private String app;
    private long openedAt = -1;
    private int quick;

    void opened(String label, long now) {
        if (!label.equals(app)) quick = 0;
        app = label;
        openedAt = now;
    }

    /** Home is back in front: the app's label on its second quick return, else null. */
    String returned(long now) {
        if (openedAt < 0) return null;
        quick = now - openedAt < QUICK_MS ? quick + 1 : 0;
        openedAt = -1;
        return quick == 2 ? app : null;
    }
}
