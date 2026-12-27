package com.gathin.tvhome;

import org.junit.Test;
import java.util.Collections;
import static org.junit.Assert.*;

public class NowPlayingPolicyTest {
    @Test public void blankMetadataCannotDisplaceValidMusic() {
        NowPlayingPolicy policy = new NowPlayingPolicy();
        assertEquals(0, policy.rank("empty", 3, " ", 1, 100));
        assertEquals(2, policy.rank("spotify", 3, "Track", 1, 100));
    }
    @Test public void neverPlayedPausedVideoIsNotAHistoryEntry() {
        assertEquals(0, new NowPlayingPolicy().rank("youtube", 2, "Video", 100, 100));
    }
    @Test public void playingOutranksPausedAndBufferingCounts() {
        NowPlayingPolicy p = new NowPlayingPolicy();
        p.rank("old", 3, "A", 10, 10);
        assertEquals(1, p.rank("old", 2, "A", 20, 30));
        assertEquals(2, p.rank("new", 6, "B", 20, 30));
    }
    @Test public void pausedUpdatesDoNotExtendItsExpiry() {
        NowPlayingPolicy p = new NowPlayingPolicy();
        p.rank("a", 3, "A", 10, 10);
        assertEquals(1, p.rank("a", 2, "A", 100, 100));
        assertEquals(0, p.rank("a", 2, "A", 180099, 180100));
    }
    @Test public void missingPlatformTimestampStartsExpiryNow() {
        NowPlayingPolicy p = new NowPlayingPolicy();
        p.rank("a", 3, "A", 0, 400000);
        assertEquals(1, p.rank("a", 2, "A", 0, 400000));
        assertEquals(180000, p.remaining("a", 400000));
    }
    @Test public void stoppedAndDestroyedSessionsCannotReappearPaused() {
        NowPlayingPolicy p = new NowPlayingPolicy();
        p.rank("a", 3, "A", 10, 10);
        p.rank("a", 1, "A", 20, 20);
        assertEquals(0, p.rank("a", 2, "A", 30, 30));
        p.rank("b", 3, "B", 40, 40);
        p.retain(Collections.emptySet());
        assertEquals(0, p.rank("b", 2, "B", 50, 50));
    }
    @Test public void fullAndShortPermissionNamesMatchExactly() {
        assertTrue(NowPlayingPolicy.allowed("other/Service:pkg/.MediaListener", "pkg", "pkg.MediaListener"));
        assertTrue(NowPlayingPolicy.allowed("pkg/pkg.MediaListener", "pkg", "pkg.MediaListener"));
        assertFalse(NowPlayingPolicy.allowed("pkg/.MediaListenerExtra", "pkg", "pkg.MediaListener"));
        assertFalse(NowPlayingPolicy.allowed("another/pkg.MediaListener", "pkg", "pkg.MediaListener"));
        assertFalse(NowPlayingPolicy.allowed(null, "pkg", "pkg.MediaListener"));
    }
    @Test public void onlySupportedPlaybackActionsAreEnabled() {
        assertTrue(NowPlayingPolicy.canToggle(true, 2));
        assertFalse(NowPlayingPolicy.canToggle(false, 2));
        assertTrue(NowPlayingPolicy.canToggle(false, 4));
        assertFalse(NowPlayingPolicy.canToggle(true, 4));
        assertTrue(NowPlayingPolicy.canToggle(true, 512));
        assertTrue(NowPlayingPolicy.canToggle(false, 512));
        assertFalse(NowPlayingPolicy.canToggle(true, 0));
    }
    @Test public void artworkIsBoundedAndAspectRatioPreserved() {
        assertArrayEquals(new int[] {96,48}, NowPlayingPolicy.artSize(4000,2000));
        assertArrayEquals(new int[] {32,48}, NowPlayingPolicy.artSize(32,48));
        assertArrayEquals(new int[] {1,96}, NowPlayingPolicy.artSize(1,100000));
    }
}
