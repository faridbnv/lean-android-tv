package com.gathin.tvhome;

/** The quiet date line under Home's capsule: the Gregorian date, then the Shamsi one. */
final class HomeDate {
    static final String SEPARATOR = " · ";
    /** Unicode first-strong isolate and its pop: a right-to-left run that cannot reorder the text around it. */
    private static final char ISOLATE = '\u2068', POP = '\u2069';

    private HomeDate() {
    }

    /** A Persian (right-to-left) run kept in its own bidi island inside a left-to-right line. */
    static String isolate(String text) {
        return text == null || text.isEmpty() ? "" : ISOLATE + text + POP;
    }

    /** "Sunday 1 November · ۱۱ آبان ۱۴۰۵". The format string leaves a double space after the weekday; it is tidied. */
    static String compose(String gregorian, String shamsi) {
        String first = gregorian == null ? "" : gregorian.trim().replaceAll("\\s+", " ");
        String second = shamsi == null ? "" : shamsi.trim();
        if (first.isEmpty()) return second;
        return second.isEmpty() ? first : first + SEPARATOR + second;
    }
}
