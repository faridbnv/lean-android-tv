package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Android's SCREEN_OFF_TIMEOUT in ms against the offered choices, including Never and values set elsewhere. */
public class ScreensaverTimeoutTest {
    @Test public void offeredValuesMapToTheirChoice() {
        assertEquals(0, ScreensaverTimeout.choice(5 * 60_000L));
        assertEquals(1, ScreensaverTimeout.choice(600_000L));   // the TV's default, 10 minutes
        assertEquals(4, ScreensaverTimeout.choice(3_600_000L));
    }

    @Test public void neverIsAndroidsMaximumAndTheLastChoice() {
        assertEquals(ScreensaverTimeout.CHOICES.length - 1, ScreensaverTimeout.choice(Integer.MAX_VALUE));
        assertTrue(ScreensaverTimeout.never(Integer.MAX_VALUE));
        assertFalse(ScreensaverTimeout.never(3_600_000L));
    }

    @Test public void aValueSetElsewhereChecksNothingAndShowsItsMinutes() {
        assertEquals(-1, ScreensaverTimeout.choice(150_000L));
        assertEquals(3, ScreensaverTimeout.minutes(150_000L));   // 2.5 min rounds to 3
        assertEquals(2, ScreensaverTimeout.minutes(120_000L));
        assertEquals(1, ScreensaverTimeout.minutes(15_000L));    // never shown as 0 minutes
    }
}
