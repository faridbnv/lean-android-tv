package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.Test;

/** Sources from what apps publish: categories from rows, stable ids, new apps off, the one-time migration. */
public class SourceCatalogTest {
    private static final String PREVIEW = SourceCatalog.PREVIEW_CHANNEL;

    @Test public void previewChannelsOfLiveAppsBecomeCategoriesInPublishedOrder() {
        SourceCatalog.Discovery found = new SourceCatalog.Discovery(60);
        found.channel("1", "tv.example.video", PREVIEW, "Recommended", "", true);
        found.channel("2", "tv.example.video", PREVIEW, "Trending", "", true);
        found.channel("3", "tv.example.tuner", "TYPE_DVB_T", "Channel 4", "", true);      // a tuner channel: not a source
        found.channel("4", "tv.example.gone", PREVIEW, "Old row", "", false);              // disabled or removed app
        Map<String, List<SourceCatalog.Category>> catalog = found.categories();
        assertEquals(Collections.singleton("tv.example.video"), catalog.keySet());
        assertEquals("Recommended", catalog.get("tv.example.video").get(0).label);
        assertEquals("Trending", catalog.get("tv.example.video").get(1).label);
        assertNull(found.program("3"));
        assertNull(found.program("4"));
    }

    @Test public void programsAreCountedPerCategoryIncludingEmptyOnes() {
        SourceCatalog.Discovery found = new SourceCatalog.Discovery(60);
        found.channel("1", "tv.example.video", PREVIEW, "Recommended", "", true);
        found.channel("2", "tv.example.video", PREVIEW, "Trending", "", true);
        found.program("1").count++;
        found.program("1").count++;
        List<SourceCatalog.Category> categories = found.categories().get("tv.example.video");
        assertEquals(2, categories.get(0).count);
        assertEquals(0, categories.get(1).count);   // listed with "Nothing shared right now"
    }

    @Test public void watchNextKindsAreCategoriesToo() {
        SourceCatalog.Discovery found = new SourceCatalog.Discovery(60);
        found.watchNext("tv.example.player", 0, true).count++;
        found.watchNext("tv.example.player", 3, true).count++;
        assertNull(found.watchNext("tv.example.player", -1, true));
        assertNull(found.watchNext("tv.example.gone", 0, false));
        List<SourceCatalog.Category> categories = found.categories().get("tv.example.player");
        assertEquals(Arrays.asList("Continue watching", "Watchlist"), Arrays.asList(categories.get(0).label, categories.get(1).label));
    }

    @Test public void idsAreStableAndUnnamedChannelsStillGetALabel() {
        assertEquals("ch:rec-7", SourceCatalog.channelId("rec-7", "Recommended", "12"));    // the app's own id wins
        assertEquals("ch:Recommended", SourceCatalog.channelId("", "Recommended", "12"));
        assertEquals("ch:#12", SourceCatalog.channelId("", " ", "12"));
        assertNotEquals(SourceCatalog.watchNextId(0), SourceCatalog.watchNextId(1));
        SourceCatalog.Discovery found = new SourceCatalog.Discovery(60);
        found.channel("1", "tv.example.video", PREVIEW, "", "", true);
        found.channel("2", "tv.example.video", PREVIEW, "", "", true);
        assertEquals(Arrays.asList("Row 1", "Row 2"), Arrays.asList(found.categories().get("tv.example.video").get(0).label,
                found.categories().get("tv.example.video").get(1).label));
    }

    @Test public void theNumberOfAppsIsBounded() {
        SourceCatalog.Discovery found = new SourceCatalog.Discovery(2);
        found.channel("1", "a.app", PREVIEW, "A", "", true);
        found.channel("2", "b.app", PREVIEW, "B", "", true);
        found.channel("3", "c.app", PREVIEW, "C", "", true);
        found.channel("4", "a.app", PREVIEW, "A2", "", true);   // a known app still gains categories
        assertEquals(new LinkedHashSet<>(Arrays.asList("a.app", "b.app")), found.categories().keySet());
        assertEquals(2, found.categoriesOf("a.app"));
    }

    @Test public void choicesAreKeptPerAppAndCategoryId() {
        Set<String> off = new HashSet<>(Collections.singleton("ch:Trending"));
        assertFalse(SourceCatalog.on(off, "ch:Trending"));
        assertTrue(SourceCatalog.on(off, "ch:A row that appeared later"));
        assertTrue(SourceCatalog.on(off, ""));
        assertNotEquals(SourceCatalog.offKey("a.app"), SourceCatalog.offKey("b.app"));
    }

    @Test public void aNewAppStaysOutUntilItIsSwitchedOn() {
        ShelfPicker.Item item = new ShelfPicker.Item("tv.example.movies", "A film", "example:film:1", "", "Movie", false, 0);
        Map<String, Integer> weights = new HashMap<>();
        assertTrue(ShelfPicker.pick(Collections.singletonList(item), Collections.emptyList(), Collections.emptyList(),
                weights, Collections.emptySet()).isEmpty());
        weights.put("tv.example.movies", 1);
        assertEquals(1, ShelfPicker.pick(Collections.singletonList(item), Collections.emptyList(), Collections.emptyList(),
                weights, Collections.emptySet()).size());
    }

    @Test public void theOldSingleFeedChoiceBecomesSwitchesShowingTheSame() {
        Map<String, String> channels = new LinkedHashMap<>();
        channels.put("ch:a", "Recommended for you");
        channels.put("ch:b", "Subscriptions");
        channels.put("ch:c", "Trending");
        channels.put("ch:d", "YouTube Music");
        channels.put("ch:e", "Free movies from YouTube");
        assertEquals(new LinkedHashSet<>(Arrays.asList("ch:b", "ch:c", "ch:d", "ch:e")), SourceCatalog.legacyFeedOff("Recommended", channels));
        assertEquals(new LinkedHashSet<>(Arrays.asList("ch:a", "ch:b", "ch:c", "ch:d")), SourceCatalog.legacyFeedOff("Free movies", channels));
        assertEquals(4, SourceCatalog.legacyFeedOff("YouTube Music", channels).size());
    }

    @Test public void theOldUnsavedDefaultsAreCarriedOverOnce() {
        Map<String, Integer> defaults = SourceCatalog.legacyDefaults();
        assertEquals(3, defaults.size());
        assertEquals(Integer.valueOf(2), defaults.get(SourceCatalog.LEGACY_FEED_OWNER));
    }

    @Test public void theRowsSayHowMuchOfAnAppIsIn() {
        assertEquals("Not included", SourceCatalog.summary(0, 5, 5, 34));
        assertEquals("Show some · 3 of 5 categories", SourceCatalog.summary(1, 3, 5, 34));
        assertEquals("Show more · all 5 categories", SourceCatalog.summary(2, 5, 5, 34));
        assertEquals("Show some", SourceCatalog.summary(1, 1, 1, 20));
        assertEquals("Show some · Nothing shared right now", SourceCatalog.summary(1, 4, 4, 0));
        assertEquals("Nothing shared right now", SourceCatalog.items(0));
        assertEquals("7 items now", SourceCatalog.items(7));
    }

    @Test public void reasonsAndShapesComeFromThePublishedData() {
        assertEquals("Trending", SourceCatalog.reason("Trending", 5, 4));     // several categories: the category
        assertEquals("Movie", SourceCatalog.reason("Prime Video", 1, 0));      // one category: the program's kind
        assertEquals("Recommended", SourceCatalog.reason("Spotify", 1, -1));
        assertEquals("Recommended", SourceCatalog.reason("Prime Video", 1, 4));   // "Clip" is no kind worth showing
        assertTrue(SourceCatalog.square(3, -1));                                // published as 1:1
        assertTrue(SourceCatalog.square(-1, 8));                                // an album
        assertFalse(SourceCatalog.square(0, 4));                                // a 16:9 clip
    }

    @Test public void runningTimesReadAsPeopleSayThem() {
        assertEquals("", SourceCatalog.length(0));
        assertEquals("", SourceCatalog.length(59_000));
        assertEquals("12 min", SourceCatalog.length(739_000));
        assertEquals("1 h", SourceCatalog.length(3_600_000));
        assertEquals("8 h 13 min", SourceCatalog.length(29_580_000));
    }

    @Test public void progressSaysWhichEpisodeAndWhatIsLeft() {
        assertEquals("S7 E3 · 47 min left", SourceCatalog.progress("7", "3", 630_000, 3_507_131));
        assertEquals("39 min left", SourceCatalog.progress("", "", 13_440_000, 15_797_698));
        assertEquals("1 h 39 min", SourceCatalog.progress("", "", 0, 5_940_005));       // not started: its length
        assertEquals("E4", SourceCatalog.progress("Special", "4", 0, 0));               // a season that is not a number
        assertEquals("S2 E4", SourceCatalog.progress("2", "4", 1_300_000, 1_307_999));  // seconds left
        assertEquals("", SourceCatalog.progress("", "", 0, 0));
    }
}
