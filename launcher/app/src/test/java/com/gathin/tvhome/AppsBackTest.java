package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

public class AppsBackTest {
    private static Set<String> set(String... names) {
        return new HashSet<>(Arrays.asList(names));
    }

    @Test public void tellsOnlyWhatWasOffAndIsOnNow() {
        assertEquals(Arrays.asList("tcl.bi", "tcl.channel"),
                AppsBack.back(set("tcl.channel", "netflix", "tcl.bi"), set("youtube", "tcl.bi", "tcl.channel")));
    }

    @Test public void anUninstalledAppAndAFirstRunTellNothing() {
        assertEquals(Collections.emptyList(), AppsBack.back(set("removed"), set("youtube")));
        assertEquals(Collections.emptyList(), AppsBack.back(set(), set("youtube", "tcl.bi")));
    }
}
