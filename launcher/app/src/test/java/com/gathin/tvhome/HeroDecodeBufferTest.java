package com.gathin.tvhome;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** The hero decode buffer (HeroImages): which pictures are decoded into it, and at what size. */
public class HeroDecodeBufferTest {
    @Test public void decodedSizeMatchesTheHeroDecode() {
        assertArrayEquals(new int[]{1280, 720}, HeroImages.decodedSize(1920, 1080));   // Prime: scaled to cover
        assertArrayEquals(new int[]{1280, 720}, HeroImages.decodedSize(1280, 720));    // YouTube maxres: as it is
        assertArrayEquals(new int[]{1280, 720}, HeroImages.decodedSize(2560, 1440));   // sampled by 2
        assertArrayEquals(new int[]{640, 480}, HeroImages.decodedSize(640, 480));      // small art is never enlarged
        assertArrayEquals(new int[]{1280, 960}, HeroImages.decodedSize(1600, 1200));   // 4:3 covers at 1280x960
        assertArrayEquals(new int[]{1680, 720}, HeroImages.decodedSize(7000, 3000));
    }

    @Test public void theBufferHoldsOneHeroPictureAndNothingLarger() {
        assertTrue(GpuBitmaps.fits(1280, 720, HeroImages.BUFFER_BYTES));
        assertTrue(GpuBitmaps.fits(640, 640, HeroImages.BUFFER_BYTES));
        assertFalse(GpuBitmaps.fits(1280, 960, HeroImages.BUFFER_BYTES));   // decoded into a bitmap of its own
        assertFalse(GpuBitmaps.fits(1281, 720, HeroImages.BUFFER_BYTES));
        assertFalse(GpuBitmaps.fits(0, 720, HeroImages.BUFFER_BYTES));
    }
}
