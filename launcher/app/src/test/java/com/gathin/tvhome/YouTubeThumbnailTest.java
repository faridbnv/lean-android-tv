package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

/** A dead custom YouTube thumbnail falls back to the video's standard one; nothing else is rewritten. */
public class YouTubeThumbnailTest {
    @Test public void aSignedCustomThumbnailFallsBackToTheStandardOne() {
        assertEquals("https://i.ytimg.com/vi/abcdefghijk/hqdefault.jpg", ShelfImages.youTubeFallback(
                "https://i.ytimg.com/vi/abcdefghijk/sddefault_custom_1.jpg?sqp=example&rs=example"));
    }

    @Test public void theStandardThumbnailIsNotRetried() {
        assertNull(ShelfImages.youTubeFallback("https://i.ytimg.com/vi/abcdefghijk/hqdefault.jpg"));
    }

    @Test public void otherHostsAndShapesAreLeftAlone() {
        assertNull(ShelfImages.youTubeFallback("https://lh3.googleusercontent.com/abc=w640"));
        assertNull(ShelfImages.youTubeFallback("http://i.ytimg.com/vi/abcdefghijk/sddefault.jpg"));
        assertNull(ShelfImages.youTubeFallback("https://i.ytimg.com.evil.example/vi/abcdefghijk/x.jpg"));
        assertNull(ShelfImages.youTubeFallback(null));
    }
}
