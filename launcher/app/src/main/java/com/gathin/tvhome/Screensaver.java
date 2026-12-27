package com.gathin.tvhome;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;

/**
 * Holding the remote's Settings button starts the screensaver now (a short press opens the panel), like the hold
 * that used to open Google's ambient mode. It asks Android to start the selected screensaver (ClockDream once chosen)
 * through System UI's standard "dream now" entry, and falls back to the launcher's own clock screen.
 */
final class Screensaver {
    /** How long the button must stay down to count as a hold; the remote need not send repeats while it is held. */
    static final long HOLD_MS = 600;

    private Screensaver() {
    }

    static boolean held(long downTime, long upTime) {
        return upTime - downTime >= HOLD_MS;
    }

    static void start(Context context) {
        Intent now = new Intent(Intent.ACTION_MAIN)
                .setClassName("com.android.systemui", "com.android.systemui.Somnambulator")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            context.startActivity(now);
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            context.startActivity(new Intent(context, ClockActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
    }
}
