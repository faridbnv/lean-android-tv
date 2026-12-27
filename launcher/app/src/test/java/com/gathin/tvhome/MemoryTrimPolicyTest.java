package com.gathin.tvhome;

import static android.content.ComponentCallbacks2.TRIM_MEMORY_BACKGROUND;
import static android.content.ComponentCallbacks2.TRIM_MEMORY_COMPLETE;
import static android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL;
import static android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW;
import static android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN;
import static com.gathin.tvhome.MemoryTrimPolicy.Release.EVERYTHING;
import static com.gathin.tvhome.MemoryTrimPolicy.Release.NOTHING;
import static com.gathin.tvhome.MemoryTrimPolicy.Release.PICTURES;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class MemoryTrimPolicyTest {
    private static final long MB = 1024 * 1024;

    @Test
    public void ordinaryBackgroundTransitionKeepsWarmResources() {
        assertEquals(NOTHING, MemoryTrimPolicy.release(TRIM_MEMORY_UI_HIDDEN, false, true));
    }

    @Test
    public void nothingGoesWhileHomeIsOnScreen() {
        for (int level : new int[]{TRIM_MEMORY_RUNNING_LOW, TRIM_MEMORY_RUNNING_CRITICAL, TRIM_MEMORY_BACKGROUND, TRIM_MEMORY_COMPLETE})
            assertEquals(NOTHING, MemoryTrimPolicy.release(level, true, true));
    }

    @Test
    public void aBackgroundProcessLetsGoOfEverything() {
        assertEquals(EVERYTHING, MemoryTrimPolicy.release(TRIM_MEMORY_BACKGROUND, false, false));
        assertEquals(EVERYTHING, MemoryTrimPolicy.release(TRIM_MEMORY_COMPLETE, false, false));
    }

    @Test
    public void runningSignalsCountOnlyWhenMemoryIsTightAndNeverCostTheTiles() {
        assertEquals(NOTHING, MemoryTrimPolicy.release(TRIM_MEMORY_RUNNING_LOW, false, false));
        assertEquals(NOTHING, MemoryTrimPolicy.release(TRIM_MEMORY_RUNNING_CRITICAL, false, false));
        assertEquals(PICTURES, MemoryTrimPolicy.release(TRIM_MEMORY_RUNNING_LOW, false, true));
        assertEquals(PICTURES, MemoryTrimPolicy.release(TRIM_MEMORY_RUNNING_CRITICAL, false, true));
    }

    @Test
    public void tightIsAnEighthOfTheMemoryOrAndroidSayingSo() {
        assertFalse(MemoryTrimPolicy.tight(530 * MB, 2048 * MB, false));   // a 2 GB TV with a video app in front
        assertTrue(MemoryTrimPolicy.tight(240 * MB, 2048 * MB, false));    // where TCL's guard starts killing
        assertTrue(MemoryTrimPolicy.tight(530 * MB, 2048 * MB, true));
    }
}
