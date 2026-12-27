package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;

import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

/** Hero renditions: the larger one a host offers comes first, the published one stays as the fallback. */
public class HeroImagesTest {
    @Test public void youTubeTriesMaxResThenThePublishedThenTheStandard() {
        assertEquals(Arrays.asList(
                "https://i.ytimg.com/vi/ABCDEFGHIJK/maxresdefault.jpg",
                "https://i.ytimg.com/vi/ABCDEFGHIJK/sddefault.jpg",
                "https://i.ytimg.com/vi/ABCDEFGHIJK/hqdefault.jpg"),
                HeroImages.candidates("https://i.ytimg.com/vi/ABCDEFGHIJK/sddefault.jpg"));
    }

    @Test public void googleImagesAreAskedForAtHeroSize() {
        assertEquals(Arrays.asList("https://lh3.googleusercontent.com/abc=w1280-h720", "https://lh3.googleusercontent.com/abc"),
                HeroImages.candidates("https://lh3.googleusercontent.com/abc"));
        assertEquals(Arrays.asList("https://lh3.googleusercontent.com/abc=w1280-h720", "https://lh3.googleusercontent.com/abc=w480-h270"),
                HeroImages.candidates("https://lh3.googleusercontent.com/abc=w480-h270"));
    }

    @Test public void otherHostsUseThePublishedPictureAsItIs() {
        assertEquals(Collections.singletonList("https://i.scdn.co/image/ab67"), HeroImages.candidates("https://i.scdn.co/image/ab67"));
        assertEquals(Collections.emptyList(), HeroImages.candidates(""));
    }

    @Test public void sampleKeepsAtLeastTheHeroSize() {
        assertEquals(1, WallpaperSize.sampleSize(1920, 1080, HeroImages.WIDTH, HeroImages.HEIGHT));   // halving would drop below 1280x720
        assertEquals(2, WallpaperSize.sampleSize(2560, 1440, HeroImages.WIDTH, HeroImages.HEIGHT));
        assertEquals(4, WallpaperSize.sampleSize(7000, 3000, HeroImages.WIDTH, HeroImages.HEIGHT));
        assertEquals(1, WallpaperSize.sampleSize(640, 640, HeroImages.WIDTH, HeroImages.HEIGHT));     // small art is never sampled down further
    }
}
