package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;

import android.view.KeyEvent;
import org.junit.Test;

/** The glass menu (nav-map "Menu row"): Up and Down stop at the ends, Left and Right stay. */
public class GlassMenuTest {
    @Test public void upAndDownStopAtTheEnds() {
        assertEquals(0, GlassMenu.next(0, 3, KeyEvent.KEYCODE_DPAD_UP));
        assertEquals(1, GlassMenu.next(0, 3, KeyEvent.KEYCODE_DPAD_DOWN));
        assertEquals(2, GlassMenu.next(2, 3, KeyEvent.KEYCODE_DPAD_DOWN));
        assertEquals(1, GlassMenu.next(2, 3, KeyEvent.KEYCODE_DPAD_UP));
    }

    @Test public void leftAndRightStay() {
        assertEquals(1, GlassMenu.next(1, 3, KeyEvent.KEYCODE_DPAD_LEFT));
        assertEquals(1, GlassMenu.next(1, 3, KeyEvent.KEYCODE_DPAD_RIGHT));
    }

    @Test public void otherKeysAreNotTheMenusToMove() {
        assertEquals(-1, GlassMenu.next(1, 3, KeyEvent.KEYCODE_BACK));
        assertEquals(-1, GlassMenu.next(1, 3, KeyEvent.KEYCODE_DPAD_CENTER));
    }
}
