package com.gathin.tvhome;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** The scrims land on the part of the picture a 16:9 screen shows. */
public class HeroScrimTest {
    @Test public void aSixteenByNinePictureIsShownWhole() {
        assertArrayEquals(new float[]{0f, 0f, 1280f, 720f}, HeroScrim.shown(1280, 720), 0.01f);
    }

    @Test public void aFourByThreePictureLosesTopAndBottom() {
        assertArrayEquals(new float[]{0f, 45f, 480f, 315f}, HeroScrim.shown(480, 360), 0.01f);
    }

    @Test public void aWidePictureLosesItsSides() {
        assertArrayEquals(new float[]{80f, 0f, 400f, 180f}, HeroScrim.shown(480, 180), 0.01f);
    }

    private static int tint(int... px) { return HeroScrim.tint(px, px.length, px.length, 1); }

    @Test public void theStageIsAlwaysDarkEnoughForWhiteTextAndKeepsTheArtsHue() {
        int yellow = tint(0xFFFFE000, 0xFFFFE000);
        int r = yellow >> 16 & 255, g = yellow >> 8 & 255, b = yellow & 255;
        assertEquals(48, r);          // 19% of full brightness
        assertTrue(g < r && b < g);
        assertEquals(0xFF303030, tint(0xFFFFFFFF, 0xFFFFFFFF));   // white art: a neutral dark grey, no made-up colour
        assertEquals(0xFF000000, tint(0xFF000000, 0xFF000000));
        assertEquals(0xFF0A0A0A, tint(0xFF0A0A0A));               // nearly black art is not lifted to grey
    }

    @Test public void colourOutweighsGreyAndOnlyTheLeftPartCounts() {
        int mixed = tint(0xFF808080, 0xFF808080, 0xFF0000FF);
        assertTrue((mixed & 255) > (mixed >> 16 & 255));
        assertEquals(tint(0xFF00FF00), HeroScrim.tint(new int[]{0xFF00FF00, 0xFFFF0000}, 2, 1, 1));
    }
}
