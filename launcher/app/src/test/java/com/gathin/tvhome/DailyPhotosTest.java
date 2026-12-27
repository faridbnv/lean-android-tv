package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

/** Wikimedia's Picture of the Day: which days are kept, the address fetched, the credit shown and what is pruned. */
public class DailyPhotosTest {
    private static String feed(int width, int height, String thumb) {
        return "{\"tfa\":{},\"image\":{\"title\":\"File:Quiet_Lake_<b>at</b>_dawn.jpg\","
                + "\"thumbnail\":{\"source\":\"" + thumb + "\",\"width\":960,\"height\":540},"
                + "\"image\":{\"source\":\"https://upload.wikimedia.org/wikipedia/commons/a/ab/Quiet_Lake_at_dawn.jpg\","
                + "\"width\":" + width + ",\"height\":" + height + "},"
                + "\"artist\":{\"html\":\"<a href=\\\"//commons.wikimedia.org/wiki/User:X\\\">Jane Doe</a>\",\"text\":\"Jane  Doe\"},"
                + "\"license\":{\"type\":\"CC BY-SA 4.0\",\"url\":\"https://creativecommons.org/licenses/by-sa/4.0\"},"
                + "\"description\":{\"text\":\"A lake.\"}}}";
    }

    private static final String THUMB = "https://upload.wikimedia.org/wikipedia/commons/thumb/a/ab/Quiet_Lake_at_dawn.jpg/"
            + "960px-Quiet_Lake_at_dawn.jpg?utm_source=commons.wikimedia.org&utm_content=thumbnail";

    @Test public void aLandscapePictureIsKeptAtThe1280pxRendition() {
        DailyPhotos.Photo photo = DailyPhotos.parse("2026-11-01", feed(6000, 4000, THUMB));
        assertNotNull(photo);
        assertEquals("https://upload.wikimedia.org/wikipedia/commons/thumb/a/ab/Quiet_Lake_at_dawn.jpg/1280px-Quiet_Lake_at_dawn.jpg",
                photo.url);
        assertEquals("Quiet Lake at dawn", photo.title);
        assertEquals("Jane Doe", photo.artist);
        assertEquals("CC BY-SA 4.0", photo.license);
        assertEquals("2026-11-01", photo.date);
    }

    @Test public void portraitSquarishSmallOrMissingDaysAreSkipped() {
        assertNull("portrait", DailyPhotos.parse("d", feed(7000, 7824, THUMB)));
        assertNull("not wide enough for 16:9", DailyPhotos.parse("d", feed(4000, 3200, THUMB)));
        assertNull("smaller than the rendition", DailyPhotos.parse("d", feed(1200, 600, THUMB)));
        assertNull("no image that day", DailyPhotos.parse("d", "{\"tfa\":{}}"));
        assertNull("not a sized thumbnail", DailyPhotos.parse("d", feed(6000, 4000,
                "https://upload.wikimedia.org/wikipedia/commons/a/ab/Quiet_Lake_at_dawn.jpg")));
        assertNull("broken JSON", DailyPhotos.parse("d", "{"));
    }

    @Test public void theRenditionRewritesOnlyTheWidthOfTheLastSegment() {
        assertEquals("https://thumb.wikimedia.org/a/b/X_960px.jpg/1280px-X_960px.jpg",
                DailyPhotos.rendition("https://thumb.wikimedia.org/a/b/X_960px.jpg/960px-X_960px.jpg?utm=1", 1280));
        assertNull(DailyPhotos.rendition("http://upload.wikimedia.org/a/960px-x.jpg", 1280));
        assertNull(DailyPhotos.rendition(null, 1280));
    }

    @Test public void theCreditNamesTitleArtistLicenceAndSource() {
        assertEquals("Quiet Lake · Jane Doe · CC BY-SA 4.0 · Wikimedia Commons",
                DailyPhotos.credit("Quiet Lake", "Jane Doe", "CC BY-SA 4.0"));
        assertEquals("Quiet Lake · Public domain · Wikimedia Commons", DailyPhotos.credit("Quiet Lake", " ", "Public domain"));
        assertEquals(60, DailyPhotos.title("File:" + String.join("", Collections.nCopies(80, "a")) + ".jpg").length());
    }

    @Test public void pruningDropsTheOldestBeyondTheLimit() {
        assertEquals(Arrays.asList("2026-10-30", "2026-10-29"),
                DailyPhotos.overflow(Arrays.asList("2026-10-29", "2026-11-01", "2026-10-31", "2026-10-30"), 2));
        assertEquals(Collections.emptyList(), DailyPhotos.overflow(Arrays.asList("2026-11-01"), 20));
    }

    @Test public void theFeedIsAskedForByDateOnly() {
        assertEquals("https://api.wikimedia.org/feed/v1/wikipedia/en/featured/2026/03/05",
                DailyPhotos.feedUrl(LocalDate.of(2026, 3, 5)));
    }
}
