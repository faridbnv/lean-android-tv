package com.gathin.tvhome;

import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;

/**
 * The focus ring drawn on a tile itself: thin white while focused, thick amber while editing. It replaces the
 * glass slab that used to spring between tiles, so focus needs no separate layer to place, scroll or animate.
 */
final class TileRing extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final float density;
    private final float focusWidth, editWidth;
    private final int focusColor, editColor;
    /** A For you card's fixed corner radius in px; negative follows the dock tile's size (AppAdapter.cornerRadius). */
    private final float radius;
    private boolean focused, editing, carried;
    private final android.graphics.Path arrow = new android.graphics.Path();

    TileRing(Resources res) {
        this(res, -1f);
    }

    TileRing(Resources res, float radiusPx) {
        radius = radiusPx;
        density = res.getDisplayMetrics().density;
        focusWidth = res.getDimension(R.dimen.ring_focus);
        editWidth = res.getDimension(R.dimen.ring_edit);
        focusColor = res.getColor(R.color.focus_ring, null);
        editColor = res.getColor(R.color.edit_amber, null);
        paint.setStyle(Paint.Style.STROKE);
    }

    /** No ring unless focused; amber and thicker when editing. */
    void set(boolean focused, boolean editing) {
        set(focused, editing, false);
    }

    /** carried adds the left and right arrow marks of a tile being moved (screen 25). */
    void set(boolean focused, boolean editing, boolean carried) {
        if (focused == this.focused && editing == this.editing && carried == this.carried) return;
        this.focused = focused;
        this.editing = editing;
        this.carried = carried;
        invalidateSelf();
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        if (!focused) return;
        float width = editing ? editWidth : focusWidth;
        paint.setColor(editing ? editColor : focusColor);
        paint.setStrokeWidth(width);
        rect.set(getBounds());
        // The stroke is centred on its path: inset by half so all of it lands inside the tile's rounded clip.
        rect.inset(width / 2f, width / 2f);
        float outer = radius >= 0f ? radius : AppAdapter.cornerRadius(getBounds().width(), density);
        float inner = Math.max(0f, outer - width / 2f);
        canvas.drawRoundRect(rect, inner, inner, paint);
        if (carried) {
            // Small arrowheads just inside the ring, at mid height, pointing out: this tile moves left or right.
            float cy = rect.centerY(), h = 5 * density, w = 4 * density, in = width + 2 * density;
            paint.setStyle(Paint.Style.FILL);
            arrow.rewind();
            arrow.moveTo(rect.left + in, cy - h); arrow.lineTo(rect.left + in - w, cy); arrow.lineTo(rect.left + in, cy + h); arrow.close();
            arrow.moveTo(rect.right - in, cy - h); arrow.lineTo(rect.right - in + w, cy); arrow.lineTo(rect.right - in, cy + h); arrow.close();
            canvas.drawPath(arrow, paint);
            paint.setStyle(Paint.Style.STROKE);
        }
    }

    @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
    @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
