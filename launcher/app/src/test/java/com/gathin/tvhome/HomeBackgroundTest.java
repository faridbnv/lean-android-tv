package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Suggestion art while For you shows something, the daily photo otherwise, the glow under the lower apps. */
public class HomeBackgroundTest {
    private static final String ART = HomeChoices.ART, SOFT = HomeChoices.SOFT, PLAIN = HomeChoices.PLAIN;

    @Test public void suggestionsShowTheirArt() {
        assertEquals(HomeBackground.Kind.ART, HomeBackground.pick(ART, true, true, false, true));
        assertEquals(HomeBackground.Kind.ART, HomeBackground.pick(ART, true, true, false, false));
    }

    @Test public void forYouOffOrEmptyShowsTheDailyPhoto() {
        assertEquals(HomeBackground.Kind.PHOTO, HomeBackground.pick(ART, false, false, false, true));
        assertEquals(HomeBackground.Kind.PHOTO, HomeBackground.pick(ART, false, true, false, true));
        assertEquals(HomeBackground.Kind.PHOTO, HomeBackground.pick(ART, true, false, false, true));
    }

    @Test public void noCachedPhotoKeepsTheGlow() {
        assertEquals(HomeBackground.Kind.GLOW, HomeBackground.pick(ART, false, false, false, false));
    }

    @Test public void theLowerAppsAlwaysSitOnTheGlow() {
        assertEquals(HomeBackground.Kind.GLOW, HomeBackground.pick(ART, true, true, true, true));
        assertEquals(HomeBackground.Kind.GLOW, HomeBackground.pick(ART, false, false, true, true));
    }

    @Test public void softAndPlainStylesAreUnchanged() {
        assertEquals(HomeBackground.Kind.GLOW, HomeBackground.pick(SOFT, false, false, false, true));
        assertEquals(HomeBackground.Kind.GLOW, HomeBackground.pick(SOFT, true, true, false, true));
        assertEquals(HomeBackground.Kind.PLAIN, HomeBackground.pick(PLAIN, false, false, false, true));
        assertEquals(HomeBackground.Kind.PLAIN, HomeBackground.pick(PLAIN, true, true, true, true));
    }
}
