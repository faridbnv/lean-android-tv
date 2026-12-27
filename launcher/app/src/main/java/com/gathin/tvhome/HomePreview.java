package com.gathin.tvhome;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

/**
 * The live preview on the left of Launcher settings (screens 18 to 20): Home in miniature, drawn from the same
 * HomeGeometry formulas as the real screen, so apps per row, cards per row, For you on or off and the wallpaper
 * choice show as they will look. Shapes only, no screenshot; nothing is allocated while drawing.
 */
final class HomePreview extends View {
    private static final float STAGE_W = 960f, STAGE_H = 540f;
    private static final int[] TILE_TINTS = {0xFF1E1F24, 0xFFF2F2F2, 0xFF101010, 0xFF3A4B6A, 0xFFF5F5F5, 0xFF2E6CF6, 0xFFE0E0E0};

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint art = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final float density;
    private int columns = 5, perRow = 3, rowsBelowDock = 1;
    private boolean forYou = true;
    private String wallpaper = HomeChoices.ART;
    private float shaderHeight = -1f;

    HomePreview(Context context) {
        super(context);
        density = context.getResources().getDisplayMetrics().density;
        setLayoutParams(new android.widget.FrameLayout.LayoutParams(Math.round(320 * density), Math.round(180 * density)));
        setClipToOutline(true);
        setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override public void getOutline(View view, android.graphics.Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), 15 * density);
            }
        });
        setElevation(12 * density);
    }

    HomePreview set(int columns, int perRow, int rowsBelowDock, boolean forYou, String wallpaper) {
        this.columns = columns;
        this.perRow = HomeGeometry.validPerRow(perRow);
        this.rowsBelowDock = rowsBelowDock;
        this.forYou = forYou;
        this.wallpaper = wallpaper;
        shaderHeight = -1f;
        invalidate();
        return this;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float k = getWidth() / STAGE_W;   // stage dp to preview px
        boolean showArt = forYou && HomeChoices.ART.equals(wallpaper);
        if (shaderHeight != getHeight()) {
            int[] colors = showArt ? new int[]{0xFF232845, 0xFF5C3F5A, 0xFFB86F55}
                    : HomeChoices.SOFT.equals(wallpaper) ? new int[]{0xFF1A1420, 0xFF2A1A26, 0xFF120E14}
                    : new int[]{0xFF15171C, 0xFF15171C, 0xFF15171C};
            art.setShader(new LinearGradient(0, 0, 0, getHeight(), colors, null, Shader.TileMode.CLAMP));
            shaderHeight = getHeight();
        }
        canvas.drawRect(0, 0, getWidth(), getHeight(), art);

        float bandTop = HomeGeometry.bandTop(columns, rowsBelowDock), bandBottom = HomeGeometry.bandBottom(columns, rowsBelowDock);
        if (forYou) {
            // The hero's two lines and the row's heading, as bars.
            fill.setColor(0xF2FFFFFF);
            bar(canvas, k, 46, 46, 260, 12);
            fill.setColor(0x99FFFFFF);
            bar(canvas, k, 46, 66, 120, 7);
            float scale = HomeGeometry.restScale(perRow, columns, rowsBelowDock);
            float cw = HomeGeometry.cardWidth(perRow) * scale, ch = HomeGeometry.cardHeight(perRow) * scale;
            float gap = HomeGeometry.cardGap() * scale, rowBottom = bandTop - 15;
            fill.setColor(0xCCFFFFFF);
            bar(canvas, k, 46, rowBottom - ch - 14, 40, 6);
            for (int i = 0; i < perRow; i++) {
                fill.setColor(i % 2 == 0 ? 0xFF6B5B7A : 0xFF8A6A5A);
                rect.set((46 + i * (cw + gap)) * k, (rowBottom - ch) * k, (46 + i * (cw + gap) + cw) * k, rowBottom * k);
                canvas.drawRoundRect(rect, 3.5f * k, 3.5f * k, fill);
            }
        }
        fill.setColor(forYou ? 0x33FFFFFF : 0x40FFFFFF);
        rect.set(22 * k, bandTop * k, (STAGE_W - 22) * k, bandBottom * k);
        canvas.drawRoundRect(rect, 31 * k, 31 * k, fill);
        float tw = HomeGeometry.tileWidth(columns), th = HomeGeometry.tileHeight(columns), tg = HomeGeometry.gap(columns);
        float tileTop = HomeGeometry.dockTileTop(columns, rowsBelowDock), radius = AppAdapter.cornerRadius(Math.round(tw * density), density) / density;
        for (int row = 0; row <= rowsBelowDock; row++) {
            float top = row == 0 ? tileTop : HomeGeometry.peekRowTop(columns, rowsBelowDock, row - 1);
            for (int i = 0; i < columns; i++) {
                fill.setColor(TILE_TINTS[(i + row * 2) % TILE_TINTS.length]);
                rect.set((46 + i * (tw + tg)) * k, top * k, (46 + i * (tw + tg) + tw) * k, (top + th) * k);
                canvas.drawRoundRect(rect, radius * k, radius * k, fill);
            }
        }
    }

    private void bar(Canvas canvas, float k, float x, float y, float w, float h) {
        rect.set(x * k, y * k, (x + w) * k, (y + h) * k);
        canvas.drawRoundRect(rect, h * k / 2f, h * k / 2f, fill);
    }
}
