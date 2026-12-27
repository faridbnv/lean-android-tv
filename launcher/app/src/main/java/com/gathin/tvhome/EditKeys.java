package com.gathin.tvhome;

/** Edit mode's navigation rules (nav-map "Edit: …"), kept pure so they can be tested. */
final class EditKeys {
    private EditKeys() {
    }

    /** Up from a dock place goes to Done, unless a tile is being carried (then Up moves it). */
    static boolean upToDone(int position, int columns, boolean carrying) {
        return !carrying && position >= 0 && position < columns;
    }

    /** While a dock place is being chosen the apps below are out of scope: Down from the dock stays. */
    static boolean downBlocked(int position, int columns, boolean choosingPlace) {
        return choosingPlace && position >= 0 && position < columns;
    }

    /**
     * A tile's opacity while editing: out-of-scope tiles at 34%. Choosing a place (or a destination for an app being
     * added) leaves the apps below out; choosing the replacement for a place leaves the other dock places out.
     */
    static float alpha(int position, int columns, boolean choosingPlace, int chosenPlace) {
        if (position < 0) return 1f;
        if (choosingPlace) return position < columns ? 1f : 0.34f;
        if (chosenPlace >= 0 && position < columns && position != chosenPlace) return 0.34f;
        return 1f;
    }
}
