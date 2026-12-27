package com.gathin.tvhome;

import java.io.File;
import java.util.Arrays;
import java.util.Comparator;

/**
 * Housekeeping for the launcher's re-downloadable files (For you thumbnails, Now Playing covers, screensaver photos).
 * They live in the app's cache dir, which Android may clear when storage runs low, and these rules keep them from
 * piling up meanwhile: no partial downloads left behind, a size cap that drops the oldest first, and nothing kept for a
 * feature that is off. Each cache is one flat folder.
 */
final class CacheFiles {
    /** Suffix of a download being written; renamed into place when complete. */
    static final String PARTIAL = ".tmp";

    private CacheFiles() {
    }

    /** Removes downloads a power cut or a stopped screensaver left half-written. */
    static void deletePartial(File dir) {
        File[] files = dir.listFiles((d, name) -> name.endsWith(PARTIAL));
        if (files != null) for (File file : files) file.delete();
    }

    /** Deletes the oldest files until the folder holds at most maxBytes. Returns the bytes left. */
    static long trim(File dir, long maxBytes) {
        File[] files = dir.listFiles(File::isFile);
        if (files == null) return 0;
        Arrays.sort(files, Comparator.comparingLong(File::lastModified));
        long size = 0;
        for (File file : files) size += file.length();
        for (File file : files) {
            if (size <= maxBytes) break;
            long length = file.length();
            if (file.delete()) size -= length;
        }
        return size;
    }

    /** Empties and removes the folder: for a feature that was switched off, or a cache that moved. */
    static void clear(File dir) {
        File[] files = dir.listFiles();
        if (files != null) for (File file : files) file.delete();
        dir.delete();
    }
}
