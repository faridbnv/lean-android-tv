package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** The cache rules: partial downloads go, the oldest go first past the cap, and a cleared cache leaves nothing. */
public class CacheFilesTest {
    @Rule public TemporaryFolder folder = new TemporaryFolder();

    private File file(File dir, String name, int bytes, long modified) throws IOException {
        File f = new File(dir, name);
        try (FileOutputStream out = new FileOutputStream(f)) { out.write(new byte[bytes]); }
        assertTrue(f.setLastModified(modified));
        return f;
    }

    @Test public void partialDownloadsAreRemovedAndCompleteOnesKept() throws IOException {
        File dir = folder.newFolder();
        File done = file(dir, "a", 10, 1000);
        File partial = file(dir, "b" + CacheFiles.PARTIAL, 10, 1000);
        CacheFiles.deletePartial(dir);
        assertTrue(done.exists());
        assertFalse(partial.exists());
    }

    @Test public void trimDropsTheOldestUntilUnderTheCap() throws IOException {
        File dir = folder.newFolder();
        File oldest = file(dir, "old", 100, 1000_000);
        File middle = file(dir, "mid", 100, 2000_000);
        File newest = file(dir, "new", 100, 3000_000);
        assertEquals(200, CacheFiles.trim(dir, 250));
        assertFalse(oldest.exists());
        assertTrue(middle.exists());
        assertTrue(newest.exists());
    }

    @Test public void clearRemovesEverythingAndTheFolder() throws IOException {
        File dir = folder.newFolder();
        file(dir, "a", 10, 1000);
        file(dir, "b" + CacheFiles.PARTIAL, 10, 1000);
        CacheFiles.clear(dir);
        assertFalse(dir.exists());
    }

    @Test public void aMissingFolderIsFine() {
        File missing = new File(folder.getRoot(), "never-made");
        CacheFiles.deletePartial(missing);
        assertEquals(0, CacheFiles.trim(missing, 10));
        CacheFiles.clear(missing);
    }
}
