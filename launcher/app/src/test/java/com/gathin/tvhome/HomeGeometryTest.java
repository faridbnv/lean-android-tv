package com.gathin.tvhome;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

/** Concept B's Home layout in dp, against the prototype's mockup pixels halved (handoff tokens.json). */
public class HomeGeometryTest {
    private static final float E = 0.01f;

    @Test public void fiveDockTilesAre150dpWide() {
        assertEquals(150f, HomeGeometry.tileWidth(5), E);            // (1736 - 4 * 59) / 5 px
        assertEquals(84.375f, HomeGeometry.tileHeight(5), E);
        assertEquals(31.25f, HomeGeometry.gridSidePadding(5), E);    // tile at 46dp, centred in a 179.5dp cell
    }

    @Test public void otherColumnCountsUseTheirOwnGaps() {
        assertEquals((868f - 3 * 24f) / 4, HomeGeometry.tileWidth(4), E);
        assertEquals((868f - 5 * 20f) / 6, HomeGeometry.tileWidth(6), E);
        assertEquals((868f - 6 * 16f) / 7, HomeGeometry.tileWidth(7), E);
    }

    @Test public void theBandSitsOnTheBottomAndThePeekRowBelowIt() {
        assertEquals(510f, HomeGeometry.bandBottom(5, 1), E);
        assertEquals(510f - 84.375f - 30f, HomeGeometry.bandTop(5, 1), E);
        assertEquals(525f, HomeGeometry.peekRowTop(5, 1, 0), E);
        // Two rows below: the band rises one tile plus its 17dp gap.
        assertEquals(510f - 84.375f - 17f, HomeGeometry.bandBottom(5, 2), E);
        assertEquals(HomeGeometry.peekRowTop(5, 2, 0) + 84.375f + 17f, HomeGeometry.peekRowTop(5, 2, 1), E);
    }

    @Test public void cardsShareTheRowWidth() {
        assertEquals(210f, HomeGeometry.cardWidth(3), E);             // (1324 - 64) / 3 px
        assertEquals(323f, HomeGeometry.cardWidth(2), E);
        assertEquals((662f - 64f) / 5, HomeGeometry.cardWidth(5), E);
        assertEquals(32f + 118.125f, HomeGeometry.rowHeight(3), E);
    }

    @Test public void theRowRestsSmallerAndWakesToFullSize() {
        assertEquals(0.78f, HomeGeometry.restScale(3, 5, 1), E);
        assertEquals(0.66f, HomeGeometry.restScale(2, 5, 1), E);
        assertEquals(1f, HomeGeometry.wakeScale(3, 5, 1), E);
        // Three rows below the dock leave less room: the row wakes only as far as it fits.
        float room = HomeGeometry.rowBottom(5, 3) - 15f;
        assertEquals(Math.min(1f, room / HomeGeometry.rowHeight(2)), HomeGeometry.wakeScale(2, 5, 3), E);
    }

    @Test public void theHeadingKeepsItsSizeWhileTheRowScales() {
        assertEquals(0.82f / 0.78f, HomeGeometry.headingScale(false, 0.78f), E);
        assertEquals(1f, HomeGeometry.headingScale(true, 1f), E);
    }

    @Test public void dockColumnsSpreadEvenlyOverTheCards() {
        // 5 apps, 3 cards: columns 0 and 1 go to card 0, 2 and 3 to card 1, 4 to card 2.
        int[] expected = {0, 0, 1, 1, 2};
        for (int column = 0; column < 5; column++) assertEquals(expected[column], HomeGeometry.cardAboveDock(column, 3, 5));
        assertEquals(4, HomeGeometry.cardAboveDock(4, 5, 5));
        assertEquals(1, HomeGeometry.cardAboveDock(6, 2, 7));
    }

    @Test public void anUnknownCardCountFallsBackToThree() {
        assertEquals(3, HomeGeometry.validPerRow(1));
        assertEquals(3, HomeGeometry.validPerRow(6));
        assertEquals(5, HomeGeometry.validPerRow(5));
    }
}
