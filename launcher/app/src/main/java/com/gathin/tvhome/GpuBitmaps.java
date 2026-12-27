package com.gathin.tvhome;

import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

/**
 * Pictures that are only ever drawn live as hardware bitmaps: one copy in graphics memory, where a software bitmap
 * was a copy in the app's memory plus the texture the renderer made of it. Whatever needs their pixels (a scrim
 * painted in, a wash, a sampled colour) is taken from the software decode first; only then is it moved over.
 * A hardware bitmap cannot be drawn into a software Canvas or read with getPixel: readable() is the guard for that.
 */
final class GpuBitmaps {
    private GpuBitmaps() {
    }

    static boolean onGpu(Bitmap bitmap) {
        return bitmap != null && bitmap.getConfig() == Bitmap.Config.HARDWARE;
    }

    /**
     * The picture as a hardware bitmap, and the software one freed; the software one itself where the graphics
     * driver refuses (then nothing changes). Off the main thread: the copy waits for its upload.
     */
    static Bitmap upload(Bitmap software) {
        if (software == null || onGpu(software)) return software;
        Bitmap gpu;
        try {
            gpu = software.copy(Bitmap.Config.HARDWARE, false);
        } catch (RuntimeException | OutOfMemoryError refused) {
            gpu = null;
        }
        if (gpu == null) return software;
        software.recycle();
        return gpu;
    }

    /**
     * A drawable a software Canvas can draw: the same one, or for a hardware bitmap a software copy of it (read back
     * from graphics memory, slow). Only a fallback; the pixels a picture needs are taken before it moves over.
     */
    static Drawable readable(Drawable drawable, Resources resources) {
        if (!(drawable instanceof BitmapDrawable)) return drawable;
        Bitmap bitmap = ((BitmapDrawable) drawable).getBitmap();
        if (!onGpu(bitmap)) return drawable;
        Bitmap copy = bitmap.copy(Bitmap.Config.ARGB_8888, false);
        return copy == null ? null : new BitmapDrawable(resources, copy);
    }

    /**
     * The same tile artwork on a hardware bitmap, or null when the copy could look different in any way: only a plain
     * BitmapDrawable (no tiling, tint filter, alpha or mipmaps) of the same size and opacity is replaced.
     */
    static BitmapDrawable sameOnGpu(Drawable drawable, Resources resources) {
        if (!(drawable instanceof BitmapDrawable) || drawable.getClass() != BitmapDrawable.class) return null;
        BitmapDrawable old = (BitmapDrawable) drawable;
        Bitmap bitmap = old.getBitmap();
        if (bitmap == null || bitmap.isRecycled() || onGpu(bitmap) || bitmap.hasMipMap()
                || old.getTileModeX() != null || old.getTileModeY() != null || old.getColorFilter() != null
                || old.getAlpha() != 255 || old.getGravity() != android.view.Gravity.FILL || old.isAutoMirrored()) return null;
        Bitmap gpu;
        try {
            gpu = bitmap.copy(Bitmap.Config.HARDWARE, false);
        } catch (RuntimeException | OutOfMemoryError refused) {
            return null;
        }
        if (gpu == null) return null;
        BitmapDrawable next = new BitmapDrawable(resources, gpu);
        if (next.getIntrinsicWidth() != old.getIntrinsicWidth() || next.getIntrinsicHeight() != old.getIntrinsicHeight()
                || next.getOpacity() != old.getOpacity() || next.getPaint().getFlags() != old.getPaint().getFlags()) {
            gpu.recycle();
            return null;
        }
        return next;
    }

    /** Whether a decode of width x height ARGB pixels fits a reused bitmap of capacity bytes (BitmapFactory.inBitmap). */
    static boolean fits(int width, int height, long capacity) {
        return width > 0 && height > 0 && (long) width * height * 4 <= capacity;
    }
}
