package com.gathin.tvhome;

import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;

/** Launcher settings' suggestion total: 3, 6, 9 or 12, with the same pin, recent and mix rules. */
public class ShelfPickerTotalTest {
    private static final String YOUTUBE = "com.google.android.youtube.tv", PRIME = "com.amazon.amazonvideo.livingroom", SPOTIFY = "com.spotify.tv.android";
    private static final List<String> SOURCES = Arrays.asList(YOUTUBE, PRIME, SPOTIFY);

    private ShelfPicker.Item item(String source, int id) { return new ShelfPicker.Item(source, "Title " + id, "item:" + id, "", "Recommended", false, 0); }
    private Map<String, Integer> weights() { Map<String, Integer> w = new LinkedHashMap<>(); for (String s : SOURCES) w.put(s, s.equals(YOUTUBE) ? 2 : 1); return w; }
    private List<ShelfPicker.Item> candidates() { List<ShelfPicker.Item> out = new ArrayList<>(); for (String s : SOURCES) for (int i = 0; i < 10; i++) out.add(item(s, i)); return out; }
    private long count(List<ShelfPicker.Item> out, String owner) { return out.stream().filter(i -> i.owner.equals(owner)).count(); }

    @Test public void everyTotalIsFilledWhenTheFeedsHaveEnough() {
        for (int total : new int[]{3, 6, 9, 12}) {
            List<ShelfPicker.Item> out = ShelfPicker.pick(candidates(), Collections.emptyList(), Collections.emptyList(), weights(), Collections.emptySet(), total);
            assertEquals(total, out.size());
        }
    }

    @Test public void twelveKeepsTheWeightedShares() {
        List<ShelfPicker.Item> out = ShelfPicker.pick(candidates(), Collections.emptyList(), Collections.emptyList(), weights(), Collections.emptySet(), 12);
        assertEquals(6, count(out, YOUTUBE));
        assertEquals(3, count(out, PRIME));
        assertEquals(3, count(out, SPOTIFY));
    }

    @Test public void threeStillHonoursTwoPinsAndOneRecent() {
        ShelfPicker.Item a = item(YOUTUBE, 0), b = item(PRIME, 0), r = item(SPOTIFY, 0);
        List<ShelfPicker.Item> out = ShelfPicker.pick(candidates(), Arrays.asList(a, b, item(PRIME, 1)), Arrays.asList(r, item(SPOTIFY, 1)), weights(), Collections.emptySet(), 3);
        assertEquals(3, out.size());
        assertEquals(a.key(), out.get(0).key());
        assertEquals(b.key(), out.get(1).key());
        assertEquals(r.key(), out.get(2).key());
    }

    @Test public void nineWithPinsAndRecentStaysUniqueAndFull() {
        ShelfPicker.Item a = item(YOUTUBE, 0), r = item(PRIME, 0);
        List<ShelfPicker.Item> out = ShelfPicker.pick(candidates(), Collections.singletonList(a), Collections.singletonList(r), weights(), Collections.emptySet(), 9);
        assertEquals(9, out.size());
        Set<String> keys = new HashSet<>(); for (ShelfPicker.Item i : out) keys.add(i.key());
        assertEquals(9, keys.size());
    }

    @Test public void anUnknownTotalFallsBackToSix() {
        assertEquals(6, ShelfPicker.validTotal(0));
        assertEquals(6, ShelfPicker.validTotal(7));
        assertEquals(12, ShelfPicker.validTotal(12));
    }
}
