package com.gathin.tvhome;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.view.KeyEvent;

/**
 * Holding the remote's Back button for a second starts the screensaver now. It asks Android to start the selected
 * screensaver (ClockDream once chosen) through System UI's standard "dream now" entry, and falls back to the
 * launcher's own clock screen.
 */
final class Screensaver {
    /** How long Back must stay down to count as a hold; the remote need not send repeats while it is held. */
    static final long HOLD_MS = 1000;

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

    /**
     * Follows Back for the key helper (HomeKeyService), which passes every event on: a short Back is never touched or
     * late. Still down after HOLD_MS, it starts the screensaver. Android then cancels that Back for the app under it,
     * and sends its repeats and release to the screensaver, which ignores them (ClockScene.startedBy).
     */
    static final class BackHold {
        private final RemoteKeys.Presses.Timer timer;
        private final Runnable start;

        BackHold(RemoteKeys.Presses.Timer timer, Runnable start) {
            this.timer = timer;
            this.start = start;
        }

        /** showing: the screensaver is up, so this press ends it and does not start it again. */
        void follow(int keyCode, int action, int repeatCount, boolean showing) {
            if (repeatCount != 0) return;
            timer.cancel(start);   // let go, or another button with it: not a hold
            if (keyCode == KeyEvent.KEYCODE_BACK && action == KeyEvent.ACTION_DOWN && !showing) timer.post(start, HOLD_MS);
        }
    }
}
