package com.gathin.tvhome;
import org.junit.Test;
import static org.junit.Assert.*;
public class PlaybackSideActionTest {
    @Test public void musicKeepsTrackNavigationWhenBothAreAdvertised() {
        assertEquals(1, NowPlayingPolicy.sideAction(16 | 8, false));
        assertEquals(1, NowPlayingPolicy.sideAction(32 | 64, true));
    }
    @Test public void podcastUsesItsStandardSeekActionsWithoutAnAppAdapter() {
        assertEquals(2, NowPlayingPolicy.sideAction(122703, false));
        assertEquals(2, NowPlayingPolicy.sideAction(122703, true));
    }
    @Test public void unsupportedDirectionsStayUnavailable() {
        assertEquals(0, NowPlayingPolicy.sideAction(2 | 4 | 256, false));
        assertEquals(0, NowPlayingPolicy.sideAction(2 | 4 | 256, true));
    }
}
