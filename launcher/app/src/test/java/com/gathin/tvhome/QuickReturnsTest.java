package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

/** Home offers a restart only after the same app was left within seconds twice in a row. */
public class QuickReturnsTest {
    private final QuickReturns returns = new QuickReturns();

    private String visit(String app, long from, long to) { returns.opened(app, from); return returns.returned(to); }

    @Test public void theSecondQuickReturnInARowNamesTheAppOnce() {
        assertNull(visit("YouTube", 0, 5_000));
        assertEquals("YouTube", visit("YouTube", 7_000, 12_000));
        assertNull(visit("YouTube", 14_000, 19_000));
    }

    @Test public void aRealVisitOrAnotherAppStartsOver() {
        visit("YouTube", 0, 5_000);
        assertNull(visit("YouTube", 7_000, 60_000));
        assertNull(visit("YouTube", 61_000, 65_000));
        assertNull(visit("Spotify", 66_000, 70_000));
    }

    @Test public void comingHomeWithoutHavingOpenedAnythingSaysNothing() {
        assertNull(returns.returned(1_000));
        visit("YouTube", 2_000, 3_000);
        assertNull(returns.returned(4_000));
    }
}
