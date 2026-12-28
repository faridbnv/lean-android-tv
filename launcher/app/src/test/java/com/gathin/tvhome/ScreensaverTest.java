package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.view.KeyEvent;

import org.junit.Test;

/** A short Back stays Back; only one held for a second starts the screensaver, once. */
public class ScreensaverTest {
    private static final int BACK = KeyEvent.KEYCODE_BACK, DOWN = KeyEvent.ACTION_DOWN, UP = KeyEvent.ACTION_UP;
    private Runnable waiting;
    private int starts;
    private final Screensaver.BackHold back = new Screensaver.BackHold(new RemoteKeys.Presses.Timer() {
        @Override public void post(Runnable hold, long delayMs) { assertEquals(Screensaver.HOLD_MS, delayMs); waiting = hold; }
        @Override public void cancel(Runnable hold) { waiting = null; }
    }, () -> starts++);

    @Test public void aSecondIsAHold() {
        assertFalse(Screensaver.held(1000, 1999));
        assertTrue(Screensaver.held(1000, 2000));
    }

    @Test public void aShortBackStartsNothing() {
        back.follow(BACK, DOWN, 0, false);
        back.follow(BACK, UP, 0, false);
        assertNull(waiting);
    }

    @Test public void aBackStillDownAfterASecondStarts() {
        back.follow(BACK, DOWN, 0, false);
        back.follow(BACK, DOWN, 1, false);   // a remote that repeats is still the same hold
        waiting.run();
        back.follow(BACK, UP, 0, true);
        assertEquals(1, starts);
        assertNull(waiting);
    }

    @Test public void backWithAnotherButtonIsNotAHold() {
        back.follow(BACK, DOWN, 0, false);
        back.follow(KeyEvent.KEYCODE_DPAD_DOWN, DOWN, 0, false);
        assertNull(waiting);
    }

    @Test public void holdingBackToEndTheScreensaverDoesNotStartItAgain() {
        back.follow(BACK, DOWN, 0, true);
        assertNull(waiting);
    }
}
