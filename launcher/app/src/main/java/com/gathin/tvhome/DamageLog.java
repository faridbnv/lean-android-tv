package com.gathin.tvhome;

import android.content.Context;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.util.Log;
import android.view.View;
import android.widget.FrameLayout;

/**
 * Home's root. With `setprop log.tag.tvhome.damage DEBUG` before Home starts, it logs every view that asks to be
 * redrawn, with its bounds: the way to see what repaints the screen on a remote press. Off, it is a FrameLayout.
 */
public class DamageLog extends FrameLayout {
    static final String TAG = "tvhome.damage";
    static final boolean ON = Log.isLoggable(TAG, Log.DEBUG);

    public DamageLog(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    public void onDescendantInvalidated(View child, View target) {
        if (ON) note("invalidate", target);
        super.onDescendantInvalidated(child, target);
    }

    @Override
    public void requestLayout() {
        if (ON) Log.d(TAG, SystemClock.uptimeMillis() + " layout root");
        super.requestLayout();
    }

    static void note(String what, View v) {
        if (!ON || v == null) return;
        int[] at = new int[2];
        v.getLocationInWindow(at);
        String id = v.getId() == NO_ID ? "" : "#" + v.getResources().getResourceEntryName(v.getId());
        Log.d(TAG, SystemClock.uptimeMillis() + " " + what + " " + v.getClass().getSimpleName() + id
                + " " + at[0] + "," + at[1] + " " + v.getWidth() + "x" + v.getHeight() + " a=" + v.getAlpha());
    }
}
