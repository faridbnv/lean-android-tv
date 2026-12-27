package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class HomeDateTest {
    @Test public void joinsTheTwoCalendarsWithADot() {
        assertEquals("Sunday 1 November · 10 Aban 1405", HomeDate.compose("Sunday 1 November", "10 Aban 1405"));
    }

    @Test public void tidiesTheDoubleSpaceTheFormatStringLeaves() {
        assertEquals("Sunday 1 November · 10 Aban 1405", HomeDate.compose("Sunday  1 November", "10 Aban 1405"));
    }

    @Test public void thePersianDateIsIsolatedSoItCannotReorderTheLine() {
        assertEquals("\u2068۱۱ آبان ۱۴۰۵\u2069", HomeDate.isolate("۱۱ آبان ۱۴۰۵"));
        assertEquals("", HomeDate.isolate(""));
    }

    @Test public void aMissingHalfLeavesTheOtherAlone() {
        assertEquals("10 Aban 1405", HomeDate.compose("", "10 Aban 1405"));
        assertEquals("Sunday 1 November", HomeDate.compose("Sunday 1 November", null));
        assertEquals("", HomeDate.compose(null, null));
    }
}
