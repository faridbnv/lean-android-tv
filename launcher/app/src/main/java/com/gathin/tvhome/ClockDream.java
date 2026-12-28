package com.gathin.tvhome;

import android.service.dreams.DreamService;
import android.view.KeyEvent;

/**
 * Screensaver: the launcher's thin clock and both dates over a daily photo, with weather, the photo's credit and
 * Now Playing in the corners (ClockScene, DreamExtras).
 * Network only while it runs: one small weather request per half hour and at most five photo days per start.
 */
public class ClockDream extends DreamService {

    private ClockScene scene;

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(false);   // any key wakes the TV back to where it was
        setFullscreen(true);
        setScreenBright(false);
        setContentView(R.layout.dream_clock);
        scene = new ClockScene(getWindow().getDecorView());
        scene.useHomeWallpaper(this);
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        return scene != null && scene.startedBy(event) || super.dispatchKeyEvent(event);
    }

    @Override
    public void onDreamingStarted() {
        super.onDreamingStarted();
        scene.start();
    }

    @Override
    public void onDreamingStopped() {
        scene.stop();
        super.onDreamingStopped();
    }

    @Override
    public void onDetachedFromWindow() {
        if (scene != null) scene.stop();
        super.onDetachedFromWindow();
    }
}
