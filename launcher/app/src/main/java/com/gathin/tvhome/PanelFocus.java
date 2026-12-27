package com.gathin.tvhome;

/**
 * Where each arrow key goes inside the control panel, as recorded from the design prototype (nav-map.json,
 * the "Panel" rows). Pure, so the JVM tests pin it. Places are numbered; {@code available} has bit n set while
 * place n can take focus (a transport control the session lacks is cleared, the Inputs pill is cleared on a
 * TV with nothing to list, the whole transport row is cleared while nothing plays).
 */
final class PanelFocus {
    /** Returned instead of a place: the arrow leaves the panel, which closes. */
    static final int CLOSE = -1;
    static final int BACK = 0, TOGGLE = 1, FORWARD = 2, OPEN = 3, LAUNCHER = 4, INPUTS = 5, WIFI = 6, TV_SETTINGS = 7;
    static final int UP = 0, DOWN = 1, LEFT = 2, RIGHT = 3;

    private static final int[] PILLS = {INPUTS, WIFI, TV_SETTINGS};

    private PanelFocus() {
    }

    /** Bit for a place, to build the {@code available} mask. */
    static int bit(int place) {
        return 1 << place;
    }

    /** Where focus starts when the panel opens: the play button, else Open, else the first pill. */
    static int initial(int available) {
        if (has(available, TOGGLE)) return TOGGLE;
        if (has(available, OPEN)) return OPEN;
        return firstPill(available);
    }

    /** Where focus goes when its place disappears (playback ended): the first pill, i.e. Inputs where there is one. */
    static int firstPill(int available) {
        for (int pill : PILLS) if (has(available, pill)) return pill;
        return LAUNCHER;
    }

    static int next(int from, int direction, int available) {
        if (from <= OPEN) {
            switch (direction) {
                case UP: return CLOSE;
                case DOWN: return from == OPEN ? firstPill(available) : LAUNCHER;
                default: return step(from, direction == LEFT ? -1 : 1, available);
            }
        }
        if (from == LAUNCHER) {
            switch (direction) {
                case UP: return hasTransport(available) ? initialTransport(available) : CLOSE;
                case RIGHT: return firstPill(available);
                default: return CLOSE;
            }
        }
        int index = from - INPUTS;
        switch (direction) {
            case UP:
                for (int i = index - 1; i >= 0; i--) if (has(available, PILLS[i])) return PILLS[i];
                return has(available, OPEN) ? OPEN : CLOSE;
            case DOWN:
                for (int i = index + 1; i < PILLS.length; i++) if (has(available, PILLS[i])) return PILLS[i];
                return CLOSE;
            case LEFT: return LAUNCHER;
            default: return from;
        }
    }

    private static int step(int from, int delta, int available) {
        for (int i = from + delta; i >= BACK && i <= OPEN; i += delta) if (has(available, i)) return i;
        return from;
    }

    private static boolean hasTransport(int available) {
        for (int i = BACK; i <= OPEN; i++) if (has(available, i)) return true;
        return false;
    }

    private static int initialTransport(int available) {
        if (has(available, TOGGLE)) return TOGGLE;
        for (int i = BACK; i <= OPEN; i++) if (has(available, i)) return i;
        return CLOSE;
    }

    private static boolean has(int available, int place) {
        return (available & bit(place)) != 0;
    }
}
