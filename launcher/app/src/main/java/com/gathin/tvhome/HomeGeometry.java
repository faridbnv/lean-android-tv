package com.gathin.tvhome;

/**
 * Concept B's Home layout, in dp on the 960 x 540 dp screen (1920 x 1080 at density 2.0, as on the TCL): the dock
 * band anchored near the bottom with the next row cut off below it, and the For you row standing on the band.
 * The numbers are the prototype's layout function (handoff tokens.json), halved from mockup pixels.
 */
final class HomeGeometry {
    static final float MARGIN = 46f;
    /** The dock row's width: the screen less a margin each side. */
    private static final float ROW_W = 868f;
    private static final float BAND_BOTTOM = 510f, BAND_PAD = 15f;
    /** Below the band: the gap to the first peeking row, and the extra between peeking rows. */
    private static final float PEEK_GAP = 15f, PEEK_PITCH_EXTRA = 17f;
    private static final float CARD_ROW_W = 662f, CARD_GAP = 16f;
    /** The For you heading's strip above the cards, the row's gap to the band, and the room kept at the top. */
    static final float ROW_HEAD = 32f;
    private static final float ROW_TO_BAND = 15f, ROOM_TOP = 15f;
    /** The row's resting scale for 2, 3, 4 and 5 cards; focus grows it to fit (wakeScale). */
    private static final float[] REST = {0.66f, 0.78f, 0.85f, 0.90f};

    private HomeGeometry() {
    }

    /** The gap between dock tiles for 4 to 7 apps per row; other counts take the 7-app gap. */
    static float gap(int columns) {
        switch (columns) {
            case 4: return 24f;
            case 5: return 29.5f;
            case 6: return 20f;
            default: return 16f;
        }
    }

    static float tileWidth(int columns) {
        return (ROW_W - (columns - 1) * gap(columns)) / columns;
    }

    static float tileHeight(int columns) {
        return tileWidth(columns) * 9f / 16f;
    }

    /** The grid's side padding: each tile is centred in a cell one gap wider than itself. */
    static float gridSidePadding(int columns) {
        return MARGIN - gap(columns) / 2f;
    }

    /** With 2 or more rows below the dock, the band rises by a row for each one past the first. */
    static float bandBottom(int columns, int rowsBelowDock) {
        return BAND_BOTTOM - (rowsBelowDock >= 2 ? (rowsBelowDock - 1) * (tileHeight(columns) + PEEK_PITCH_EXTRA) : 0f);
    }

    static float bandTop(int columns, int rowsBelowDock) {
        return bandBottom(columns, rowsBelowDock) - tileHeight(columns) - 2 * BAND_PAD;
    }

    static float dockTileTop(int columns, int rowsBelowDock) {
        return bandTop(columns, rowsBelowDock) + BAND_PAD;
    }

    /** Top of the r-th row (from 0) peeking out below the band. */
    static float peekRowTop(int columns, int rowsBelowDock, int row) {
        return bandBottom(columns, rowsBelowDock) + PEEK_GAP + row * (tileHeight(columns) + PEEK_PITCH_EXTRA);
    }

    static float cardWidth(int perRow) {
        return (CARD_ROW_W - (perRow - 1) * CARD_GAP) / perRow;
    }

    static float cardHeight(int perRow) {
        return cardWidth(perRow) * 9f / 16f;
    }

    static float cardGap() {
        return CARD_GAP;
    }

    /** The row unscaled: its heading strip and the cards. */
    static float rowHeight(int perRow) {
        return ROW_HEAD + cardHeight(perRow);
    }

    static float rowBottom(int columns, int rowsBelowDock) {
        return bandTop(columns, rowsBelowDock) - ROW_TO_BAND;
    }

    private static float room(int columns, int rowsBelowDock) {
        return rowBottom(columns, rowsBelowDock) - ROOM_TOP;
    }

    static float restScale(int perRow, int columns, int rowsBelowDock) {
        return Math.min(REST[validPerRow(perRow) - 2], room(columns, rowsBelowDock) / rowHeight(perRow));
    }

    /** The row while a card or Sources has focus: full size unless the room above the band is shorter. */
    static float wakeScale(int perRow, int columns, int rowsBelowDock) {
        return Math.min(1f, room(columns, rowsBelowDock) / rowHeight(perRow));
    }

    /** The heading keeps its size while the row scales: 0.82 at rest, 1 with focus, never under 0.72. */
    static float headingScale(boolean awake, float rowScale) {
        return Math.max(awake ? 1f : 0.82f, 0.72f) / rowScale;
    }

    /** The card in the current group above a dock column: columns are spread evenly over the cards. */
    static int cardAboveDock(int column, int perRow, int columns) {
        return Math.max(0, Math.min(perRow - 1, column * perRow / Math.max(1, columns)));
    }

    /** Cards per row: 2 to 5, else the default 3. */
    static int validPerRow(int perRow) {
        return perRow >= 2 && perRow <= 5 ? perRow : 3;
    }
}
