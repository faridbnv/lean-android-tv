package com.gathin.tvhome;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** A press opens the panel; only a hold of 0.6 s or more starts the screensaver. */
public class ScreensaverTest {
    @Test public void aShortPressIsNotAHold() {
        assertFalse(Screensaver.held(1000, 1150));
        assertFalse(Screensaver.held(1000, 1599));
    }

    @Test public void holdingForSixTenthsOfASecondIs() {
        assertTrue(Screensaver.held(1000, 1600));
        assertTrue(Screensaver.held(1000, 3000));
    }
}
