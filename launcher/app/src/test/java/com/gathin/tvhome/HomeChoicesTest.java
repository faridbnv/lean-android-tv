package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Choice pages open on the checked row: the saved value's place among the offered ones, or none. */
public class HomeChoicesTest {
    @Test public void offeredValuesMapToTheirRow() {
        assertEquals(0, HomeChoices.indexOf(new int[]{4, 5, 6, 7}, 4));
        assertEquals(2, HomeChoices.indexOf(new int[]{4, 5, 6, 7}, 6));
        assertEquals(1, HomeChoices.indexOf(HomeChoices.WALLPAPERS, HomeChoices.SOFT));
        assertEquals(1, HomeChoices.indexOf(new int[]{3, 6, 9, 12}, 6));
    }

    @Test public void aValueThatIsNotOfferedChecksNoRow() {
        assertEquals(-1, HomeChoices.indexOf(new int[]{2, 3, 4, 5}, 7));
        assertEquals(-1, HomeChoices.indexOf(HomeChoices.WALLPAPERS, "photo"));
    }

    @Test public void eachPlaceKeepsItsOwnCalendars() {
        java.util.Set<String> keys = new java.util.HashSet<>();
        for (String place : HomeChoices.DATE_PLACES) for (boolean persian : new boolean[]{false, true}) keys.add(HomeChoices.dateKey(place, persian));
        assertEquals(4, keys.size());
    }
}
