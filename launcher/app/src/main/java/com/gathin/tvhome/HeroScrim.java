package com.gathin.tvhome;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ComposeShader;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;

/**
 * The hero's two scrims, the dark lower part and the soft corner behind the title, painted into the picture itself
 * once instead of being two more layers over the whole screen on every frame. Measured on a TCL (Mali-G31), the graphics chip
 * was the bottleneck (about 17 ms a frame) and these layers were most of a full screen of extra painting.
 * The gradients are placed in the part of the picture the screen shows (centre crop to 16:9), so they land where
 * the design puts them whatever the picture's shape.
 * A suggestion's art gets a whole stage instead (compose): thumbnails carry large printed words and faces of their
 * own, and a title laid over them could not be read whatever the scrim.
 */
final class HeroScrim {
    /** rgb(6,7,10) at 0, 46, 86 and 94% from 38% of the screen's height down to its bottom. */
    private static final int[] LOWER = {0x0006070A, 0x7506070A, 0xDB06070A, 0xF006070A};
    private static final float[] LOWER_AT = {0.38f, 0.62f, 0.82f, 1f};
    /** The title's corner: rgb(6,7,10) at 62% fading out over 700 x 240 dp of the 960 x 540 dp screen. */
    private static final int[] CORNER = {0x9E06070A, 0x0006070A};
    private static final float CORNER_W = 700f / 960f, CORNER_H = 240f / 540f;

    private HeroScrim() {
    }

    /** The part of a w x h picture a 16:9 screen shows with centre crop, as {left, top, right, bottom}. */
    static float[] shown(int w, int h) {
        float screen = 16f / 9f;
        if (w / (float) h > screen) {
            float shownW = h * screen;
            return new float[]{(w - shownW) / 2f, 0f, (w + shownW) / 2f, h};
        }
        float shownH = w / screen;
        return new float[]{0f, (h - shownH) / 2f, w, (h + shownH) / 2f};
    }

    /** Paints both scrims into a mutable bitmap. */
    static void bake(Bitmap picture) {
        float[] r = shown(picture.getWidth(), picture.getHeight());
        float left = r[0], top0 = r[1], right = r[2], bottom = r[3], width = right - left, height = bottom - top0;
        Canvas canvas = new Canvas(picture);
        Paint paint = new Paint();
        paint.setDither(true);   // smooth steps in the dark gradient
        float top = top0 + height * LOWER_AT[0];
        float[] at = new float[LOWER_AT.length];
        for (int i = 0; i < at.length; i++) at[i] = (LOWER_AT[i] - LOWER_AT[0]) / (1f - LOWER_AT[0]);
        paint.setShader(new LinearGradient(0, top, 0, bottom, LOWER, at, Shader.TileMode.CLAMP));
        canvas.drawRect(left, top, right, bottom, paint);
        float cw = width * CORNER_W, ch = height * CORNER_H;
        RadialGradient corner = new RadialGradient(0, 0, cw, CORNER, new float[]{0f, 1f}, Shader.TileMode.CLAMP);
        Matrix squeeze = new Matrix();
        squeeze.setScale(1f, ch / cw);
        squeeze.postTranslate(left, top0);
        corner.setLocalMatrix(squeeze);
        paint.setShader(corner);
        canvas.drawRect(left, top0, left + cw, top0 + ch, paint);
    }

    /** The art's share of the stage's width, at the top right; the title has the rest, and the art's faded edge. */
    static final float ART_W = 0.66f;
    /** How far the art's left edge takes to appear, and where down the art its lower edge starts to go. */
    private static final float LEFT_FADE = 0.45f, BOTTOM_FADE = 0.48f;
    /** The stage colour's limits: dark enough for white text on any art, coloured enough to belong to it. */
    private static final float TINT_VALUE = 0.19f, TINT_SATURATION = 0.70f;
    private static final int PREVIEW_W = 384, PREVIEW_H = 216;
    /** A smoothstep in six steps: a straight ramp shows where it starts and ends. */
    private static final float[] EASE_AT = {0f, 0.2f, 0.4f, 0.6f, 0.8f, 1f};

    /**
     * The hero's stage for one suggestion, over all of out: its art at the top right, fading left and down into a dark
     * colour taken from the art's own left side, so the title stands on a calm field that still belongs to the
     * picture. The lower part darkens for the row, and the top right corner for the clock. Everything is painted
     * once, here, into the one picture the screen then draws.
     */
    static void compose(Bitmap art, Bitmap out) {
        int width = out.getWidth(), height = out.getHeight(), tint = tint(art);
        float artW = width * ART_W, artH = artW * 9f / 16f, left = width - artW;
        float[] r = shown(art.getWidth(), art.getHeight());
        Canvas canvas = new Canvas(out);
        canvas.drawColor(tint);
        Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
        paint.setDither(true);
        canvas.drawBitmap(art, new Rect(Math.round(r[0]), Math.round(r[1]), Math.round(r[2]), Math.round(r[3])),
                new RectF(left, 0, width, artH), paint);
        paint.setShader(new LinearGradient(left, 0, left + artW * LEFT_FADE, 0, eased(tint, 1f, 0f), EASE_AT, Shader.TileMode.CLAMP));
        canvas.drawRect(left - 1, 0, left + artW * LEFT_FADE, artH + 1, paint);
        paint.setShader(new LinearGradient(0, artH * BOTTOM_FADE, 0, artH, eased(tint, 0f, 1f), EASE_AT, Shader.TileMode.CLAMP));
        canvas.drawRect(left - 1, artH * BOTTOM_FADE, width, artH + 1, paint);
        paint.setShader(new LinearGradient(0, height * 0.45f, 0, height * 0.95f, eased(0x06070A, 0f, 0.8f), EASE_AT, Shader.TileMode.CLAMP));
        canvas.drawRect(0, height * 0.45f, width, height, paint);
        // The clock and the date line: even across their whole width, since art often has white words right there.
        paint.setShader(new ComposeShader(
                new LinearGradient(0, height * 0.14f, 0, height * 0.36f, eased(0x06070A, 0.68f, 0f), EASE_AT, Shader.TileMode.CLAMP),
                new LinearGradient(width * 0.52f, 0, width * 0.70f, 0, eased(0, 0f, 1f), EASE_AT, Shader.TileMode.CLAMP),
                PorterDuff.Mode.DST_IN));
        canvas.drawRect(width * 0.52f, 0, width, height * 0.36f, paint);
        out.setHasAlpha(false);   // opaque: the screen draws it without blending
    }

    /** The stage from a card's thumbnail, small, for a first visit until the sharp picture is there. */
    static Bitmap preview(Bitmap thumbnail) {
        Bitmap out = Bitmap.createBitmap(PREVIEW_W, PREVIEW_H, Bitmap.Config.ARGB_8888);
        compose(thumbnail, out);
        return out;
    }

    private static int[] eased(int rgb, float from, float to) {
        int[] out = new int[EASE_AT.length];
        for (int i = 0; i < out.length; i++) {
            float t = EASE_AT[i], alpha = from + (to - from) * t * t * (3 - 2 * t);
            out[i] = Math.round(alpha * 255) << 24 | rgb & 0xFFFFFF;
        }
        return out;
    }

    private static int tint(Bitmap art) {
        Bitmap small = Bitmap.createScaledBitmap(art, HeroArt.W, HeroArt.H, true);
        int[] px = new int[HeroArt.W * HeroArt.H];
        small.getPixels(px, 0, HeroArt.W, 0, 0, HeroArt.W, HeroArt.H);
        if (small != art) small.recycle();
        return tint(px, HeroArt.W, HeroArt.W * 17 / 48, HeroArt.H * 22 / 27);
    }

    /**
     * The stage colour: the average of the picture's upper left part (columns x rows), where the art fades into it, so
     * the two meet without a seam. Coloured pixels count for more than grey ones; then dark, and not too vivid.
     */
    static int tint(int[] px, int stride, int columns, int rows) {
        double red = 0, green = 0, blue = 0, sum = 0;
        for (int y = 0; y < rows; y++) for (int x = 0; x < columns; x++) {
            int p = px[y * stride + x], r = p >> 16 & 255, g = p >> 8 & 255, b = p & 255;
            double weight = 13 + Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b));
            red += r * weight; green += g * weight; blue += b * weight; sum += weight;
        }
        double max = Math.max(red, Math.max(green, blue)), min = Math.min(red, Math.min(green, blue));
        double saturation = max == 0 ? 0 : Math.min(TINT_SATURATION, (max - min) / max), spread = Math.max(1e-6, max - min);
        // A nearly black picture keeps a stage as dark as itself.
        double value = Math.min(TINT_VALUE, max / sum / 255);
        int out = 0xFF;
        for (double c : new double[]{red, green, blue})
            out = out << 8 | (int) Math.round(255 * value * (1 - saturation * (max - c) / spread));
        return out;
    }

    /** A scrimmed copy of a picture that is shared with something else (the band's frost). */
    static Bitmap copy(Bitmap picture) {
        Bitmap copy = picture.copy(Bitmap.Config.ARGB_8888, true);
        if (copy != null) bake(copy);
        return copy;
    }
}
