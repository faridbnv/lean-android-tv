package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Edit mode's navigation (nav-map "Edit: …") and its out-of-scope dimming. */
public class EditKeysTest {
    @Test public void upFromADockPlaceGoesToDoneUnlessATileIsCarried() {
        assertTrue(EditKeys.upToDone(0, 5, false));
        assertTrue(EditKeys.upToDone(4, 5, false));
        assertFalse(EditKeys.upToDone(5, 5, false));     // a lower app: Up goes to the row above
        assertFalse(EditKeys.upToDone(2, 5, true));      // carrying: Up moves the tile
        assertFalse(EditKeys.upToDone(-1, 5, false));
    }

    @Test public void choosingAPlaceKeepsFocusInTheDock() {
        assertTrue(EditKeys.downBlocked(3, 5, true));
        assertFalse(EditKeys.downBlocked(3, 5, false));
        assertFalse(EditKeys.downBlocked(6, 5, true));
    }

    @Test public void outOfScopeTilesAreDimmed() {
        assertEquals(1f, EditKeys.alpha(2, 5, true, -1), 0f);
        assertEquals(0.34f, EditKeys.alpha(7, 5, true, -1), 0f);     // choosing a place: apps below are out
        assertEquals(0.34f, EditKeys.alpha(1, 5, false, 3), 0f);     // replacement for place 3: other places out
        assertEquals(1f, EditKeys.alpha(3, 5, false, 3), 0f);
        assertEquals(1f, EditKeys.alpha(8, 5, false, 3), 0f);        // any lower app can be the replacement
        assertEquals(1f, EditKeys.alpha(2, 5, false, -1), 0f);       // reorder at rest: nothing dimmed
    }
}
