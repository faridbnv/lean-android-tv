package com.gathin.tvhome;

import static com.gathin.tvhome.PanelFocus.*;
import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** The control panel's arrow keys, from the prototype's recorded navigation map. */
public class PanelFocusTest {
    private static int mask(int... places) {
        int m = 0;
        for (int p : places) m |= bit(p);
        return m;
    }

    private static final int PLAYER = mask(BACK, TOGGLE, FORWARD, OPEN, LAUNCHER, INPUTS, WIFI, TV_SETTINGS);
    private static final int NO_PLAYER = mask(LAUNCHER, INPUTS, WIFI, TV_SETTINGS);

    @Test public void transportMovesAcrossTheRowAndStopsAtItsEnds() {
        assertEquals(BACK, next(TOGGLE, LEFT, PLAYER));
        assertEquals(FORWARD, next(TOGGLE, RIGHT, PLAYER));
        assertEquals(BACK, next(BACK, LEFT, PLAYER));
        assertEquals(FORWARD, next(OPEN, LEFT, PLAYER));
        assertEquals(OPEN, next(OPEN, RIGHT, PLAYER));
    }

    @Test public void aControlTheSessionLacksIsSkipped() {
        int noBack = PLAYER & ~bit(BACK);
        assertEquals(TOGGLE, next(TOGGLE, LEFT, noBack));
        int noForward = PLAYER & ~bit(FORWARD);
        assertEquals(OPEN, next(TOGGLE, RIGHT, noForward));
        assertEquals(TOGGLE, next(OPEN, LEFT, noForward));
    }

    @Test public void upFromTheTransportRowClosesAndDownGoesToTheLauncherTile() {
        assertEquals(CLOSE, next(TOGGLE, UP, PLAYER));
        assertEquals(CLOSE, next(OPEN, UP, PLAYER));
        assertEquals(LAUNCHER, next(BACK, DOWN, PLAYER));
        assertEquals(LAUNCHER, next(TOGGLE, DOWN, PLAYER));
        assertEquals(LAUNCHER, next(FORWARD, DOWN, PLAYER));
    }

    @Test public void openGoesDownToInputs() {
        assertEquals(INPUTS, next(OPEN, DOWN, PLAYER));
    }

    @Test public void launcherTileWithAPlayerGoesUpToThePlayButton() {
        assertEquals(TOGGLE, next(LAUNCHER, UP, PLAYER));
        assertEquals(BACK, next(LAUNCHER, UP, PLAYER & ~bit(TOGGLE)));
        assertEquals(INPUTS, next(LAUNCHER, RIGHT, PLAYER));
        assertEquals(CLOSE, next(LAUNCHER, DOWN, PLAYER));
        assertEquals(CLOSE, next(LAUNCHER, LEFT, PLAYER));
    }

    @Test public void launcherTileWithoutAPlayerClosesUpDownAndLeft() {
        assertEquals(CLOSE, next(LAUNCHER, UP, NO_PLAYER));
        assertEquals(CLOSE, next(LAUNCHER, DOWN, NO_PLAYER));
        assertEquals(CLOSE, next(LAUNCHER, LEFT, NO_PLAYER));
        assertEquals(INPUTS, next(LAUNCHER, RIGHT, NO_PLAYER));
    }

    @Test public void pillsRunDownTheRightColumn() {
        assertEquals(WIFI, next(INPUTS, DOWN, NO_PLAYER));
        assertEquals(TV_SETTINGS, next(WIFI, DOWN, NO_PLAYER));
        assertEquals(CLOSE, next(TV_SETTINGS, DOWN, NO_PLAYER));
        assertEquals(INPUTS, next(WIFI, UP, NO_PLAYER));
        assertEquals(WIFI, next(TV_SETTINGS, UP, NO_PLAYER));
    }

    @Test public void topPillGoesUpToOpenWithAPlayerAndClosesWithout() {
        assertEquals(OPEN, next(INPUTS, UP, PLAYER));
        assertEquals(CLOSE, next(INPUTS, UP, NO_PLAYER));
    }

    @Test public void pillsGoLeftToTheLauncherTileAndStayOnRight() {
        for (int pill : new int[] {INPUTS, WIFI, TV_SETTINGS}) {
            assertEquals(LAUNCHER, next(pill, LEFT, PLAYER));
            assertEquals(pill, next(pill, RIGHT, PLAYER));
        }
    }

    @Test public void withoutInputsTheNextPillTakesItsPlace() {
        int noInputs = PLAYER & ~bit(INPUTS);
        assertEquals(WIFI, next(OPEN, DOWN, noInputs));
        assertEquals(WIFI, next(LAUNCHER, RIGHT, noInputs));
        assertEquals(OPEN, next(WIFI, UP, noInputs));
        assertEquals(CLOSE, next(WIFI, UP, NO_PLAYER & ~bit(INPUTS)));
    }

    @Test public void focusStartsOnPlayThenOpenThenTheFirstPill() {
        assertEquals(TOGGLE, initial(PLAYER));
        assertEquals(OPEN, initial(PLAYER & ~bit(TOGGLE)));
        assertEquals(INPUTS, initial(NO_PLAYER));
        assertEquals(WIFI, initial(NO_PLAYER & ~bit(INPUTS)));
    }

    @Test public void whenPlaybackEndsFocusFallsBackToInputs() {
        assertEquals(INPUTS, firstPill(NO_PLAYER));
        assertEquals(WIFI, firstPill(NO_PLAYER & ~bit(INPUTS)));
    }
}
