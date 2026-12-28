package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** The row goes through everything an app shares before it shows a title again, and stands still between turns. */
public class ShelfTurnsTest {
    private static final long TURN = ShelfTurns.TURN_MS;

    private static ShelfPicker.Item item(int id) { return new ShelfPicker.Item("app.tv", "Title " + id, "item:" + id, "", "", false, 0); }
    private static List<ShelfPicker.Item> items(int from, int to) {
        List<ShelfPicker.Item> out = new ArrayList<>();
        for (int i = from; i < to; i++) out.add(item(i));
        return out;
    }
    private static List<String> show(ShelfTurns turns, List<ShelfPicker.Item> items, int count) {
        List<String> out = new ArrayList<>();
        for (ShelfPicker.Item item : turns.order(items).subList(0, count)) { turns.shown(item); out.add(item.title); }
        return out;
    }

    @Test public void theOrderStandsStillUntilTheNextTurn() {
        ShelfTurns turns = new ShelfTurns("", 0);
        List<String> first = show(turns, items(0, 14), 4);
        assertEquals(first, show(turns, items(0, 14), 4));
        assertFalse(turns.due(TURN - 1));
        assertTrue(turns.due(TURN));
        turns.next(TURN);
        assertFalse(turns.due(TURN + 1));
        assertTrue(Collections.disjoint(first, show(turns, items(0, 14), 4)));
    }

    @Test public void everyTitleHasItsTurnBeforeOneComesBack() {
        ShelfTurns turns = new ShelfTurns("", 0);
        Set<String> shown = new HashSet<>();
        for (int i = 0; i < 3; i++) { shown.addAll(show(turns, items(0, 12), 4)); turns.next(i); }
        assertEquals(12, shown.size());
        assertEquals("Title 0", show(turns, items(0, 12), 4).get(0));   // then the longest ago
    }

    @Test public void newTitlesComeFirstAndSurviveARestart() {
        ShelfTurns turns = new ShelfTurns("", 0);
        show(turns, items(0, 4), 4);
        ShelfTurns restarted = new ShelfTurns(turns.save(), 5);
        assertEquals("Title 4", restarted.order(items(0, 6)).get(0).title);
        assertEquals("Title 5", restarted.order(items(0, 6)).get(1).title);
        assertEquals("Title 0", restarted.order(items(0, 6)).get(2).title);
    }

    @Test public void aListThatFitsKeepsItsOrder() {
        ShelfTurns turns = new ShelfTurns("", 0);
        List<String> first = show(turns, items(0, 4), 4);
        turns.next(TURN);
        assertEquals(first, show(turns, items(0, 4), 4));
    }

    @Test public void whatItRemembersIsBoundedAndBrokenNotesAreIgnored() {
        ShelfTurns turns = new ShelfTurns("12,x,,", 0);
        show(turns, items(0, 500), 500);
        assertEquals(200, turns.save().split(",").length);
    }
}
