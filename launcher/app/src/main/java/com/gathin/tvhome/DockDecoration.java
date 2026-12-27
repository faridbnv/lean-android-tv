package com.gathin.tvhome;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

/** Draws the tvOS style lighter band behind the first (dock) row and adds a gap below it. */
public class DockDecoration extends RecyclerView.ItemDecoration {

    private final int dockSize;
    private final float density;
    private final Paint band = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private boolean editing;
    private final Paint editFill = new Paint(Paint.ANTI_ALIAS_FLAG), editEdge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint badge = new Paint(Paint.ANTI_ALIAS_FLAG), badgeText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final String[] NUMBERS = {"1", "2", "3", "4", "5", "6", "7", "8"};
    /** The rim's resting white (14%) and its brighter top edge (34%), see {@link #onDraw}. */
    private static final int RIM = 0x24FFFFFF, SPECULAR = 0x57FFFFFF;

    /** Extra band below the tiles for their names (always_show_names), in px. */
    private final float namesRoom;
    /** Light glass like the top bar's pills (config.xml dock_glass): a white tint that fades downwards. */
    private final boolean lightGlass;
    /** Padding all round the tiles equal to the gap between them (config.xml dock_even_padding). */
    private final boolean evenPadding;
    /** The band's top and bottom the glass gradient was made for; it is remade when they move. */
    private float shaderTop = Float.NaN, shaderBottom = Float.NaN;
    /** The band top the edge's specular gradient was made for. */
    private float edgeTop = Float.NaN;
    /** Concept B: the band 22dp from the screen's edges, and the next row 15dp under it (see getItemOffsets). */
    private boolean stage;
    /**
     * Concept B's frost: the hero's softened artwork (HeroArt, 48x27) stretched over the screen and drawn only
     * inside the band, under a light tint. A shader on the round rect, so no clip path and no blur.
     */
    private final Paint wash = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private Bitmap washBitmap;
    /** Draw the band and its edge (config.xml dock_band); false leaves the tiles floating on the wallpaper. */
    private final boolean bandVisible;
    /** single_row: the tiles after the dock share its row, so they take the same offsets to stay level with it. */
    private final boolean singleRow;
    /** dock_band_all: in a single row, the band runs behind every app instead of the dock apps only. */
    private final boolean bandAll;

    /**
     * @param translucent the cinematic shelf's band: the artwork and the glow show through it.
     * @param names       the dock tiles show their names, so the band reaches down over them.
     * @param opacity     the plain band's opacity in percent (dock_opacity), so a wallpaper can show through it.
     * @param lightGlass  a light frosted band like the pills, for a sky or wallpaper behind it.
     * @param evenPadding the band's padding is the gap between the tiles on all four sides (dock_even_padding).
     * @param bandVisible false skips the band and its edge, so the tiles float on the wallpaper (dock_band).
     * @param singleRow   every app sits in the dock's row (single_row); the band covers the dock apps only, unless bandAll.
     * @param bandAll     with singleRow, the band runs behind every app in the row (dock_band_all).
     */
    DockDecoration(int dockSize, float density, boolean translucent, boolean names, int opacity, boolean lightGlass,
                   boolean evenPadding, boolean bandVisible, boolean singleRow, boolean bandAll) {
        this.dockSize = dockSize;
        this.singleRow = singleRow;
        this.bandAll = singleRow && bandAll;
        this.density = density;
        this.namesRoom = names ? 22 * density : 0;
        this.lightGlass = lightGlass;
        this.evenPadding = evenPadding;
        this.bandVisible = bandVisible;
        // Concept B glass: rgb(38,40,46) at 72% with no art behind the band, rgb(14,15,20) at 55% over the cinematic
        // shelf's artwork, with a 0.75dp rim: white 34% along the top edge, 14% round the rest.
        band.setColor(translucent ? 0x8C0E0F14 : 0xB826282E);
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(0.75f * density);
        edge.setColor(lightGlass ? 0x38FFFFFF : RIM);
        editFill.setColor(0x12FFC24D);
        editEdge.setStyle(Paint.Style.STROKE);
        editEdge.setStrokeWidth(1.5f * density);
        editEdge.setColor(0x8CFFC24D);
        editEdge.setPathEffect(new android.graphics.DashPathEffect(new float[]{4 * density, 3 * density}, 0));
        badge.setColor(0xFFFFC24D);
        badgeText.setColor(0xFF2A2010);
        badgeText.setTextAlign(Paint.Align.CENTER);
        badgeText.setTextSize(12 * density * 1.0f);
    }

    void setStage(boolean value) {
        stage = value;
        // rgba(16,17,22,.20) over the frost, as one colour filter on the frost itself (80% of it plus 20% of the
        // tint), so the band costs one pass instead of two.
        wash.setColorFilter(new android.graphics.LightingColorFilter(0xCCCCCC, 0x030304));
    }

    /** The frost behind the band, or none (null): the plain glass then. True when it changed. */
    boolean setWash(Bitmap soft, int screenW, int screenH) {
        if (soft == washBitmap) return false;
        washBitmap = soft;
        if (soft == null || screenW <= 0 || screenH <= 0) {
            wash.setShader(null);
            washBitmap = null;
            return true;
        }
        BitmapShader shader = new BitmapShader(soft, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        Matrix stretch = new Matrix();
        // The grid starts at the screen's top left in concept B, so its canvas is the screen's.
        stretch.setScale(screenW / (float) soft.getWidth(), screenH / (float) soft.getHeight());
        shader.setLocalMatrix(stretch);
        wash.setShader(shader);
        return true;
    }

    /** Concentric corners: the band's radius is the tiles' radius plus the band's padding around them. */
    static float radiusPx(float tileRadiusPx, float paddingPx) {
        return tileRadiusPx + paddingPx;
    }

    /**
     * The band's padding on every side for dock_even_padding: the gap between two dock tiles (a cell minus its tile, as
     * AppAdapter.tileWidthPx lays them out), capped by the room the grid leaves at its edges.
     */
    static float evenPaddingPx(int innerWidthPx, int columns, int tileWidthPx, float roomPx) {
        float gap = columns > 0 ? innerWidthPx / (float) columns - tileWidthPx : 0f;
        return Math.max(0f, Math.min(gap, roomPx));
    }

    @Override
    public void getItemOffsets(@NonNull Rect outRect, @NonNull View view, @NonNull RecyclerView parent,
                               @NonNull RecyclerView.State state) {
        int pos = parent.getChildAdapterPosition(view);
        if (pos >= 0 && (singleRow || pos < dockSize)) {
            outRect.top = (int) (6 * density);
            // Concept B: the dock's hidden names leave 45dp to the next row's tile; the design wants 30 (15 under the band).
            outRect.bottom = stage ? -Math.round(15 * density) : (int) (12 * density);
        }
    }

    @Override
    public void onDraw(@NonNull Canvas c, @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
        if (!bandVisible) return;
        boolean any = false;
        int cardWidth = 0;
        for (int i = 0; i < parent.getChildCount(); i++) {
            View child = parent.getChildAt(i);
            int pos = parent.getChildAdapterPosition(child);
            if (pos < 0 || (!bandAll && pos >= dockSize)) continue;
            RecyclerView.ViewHolder vh = parent.getChildViewHolder(child);
            View card = vh instanceof AppAdapter.Holder ? ((AppAdapter.Holder) vh).card : child.findViewById(R.id.card);
            if (card == null) continue;
            float l = child.getLeft() + card.getLeft();
            float t = child.getTop() + card.getTop() + child.getTranslationY();
            float r = l + card.getWidth();
            float b = t + card.getHeight();
            cardWidth = card.getWidth();
            if (!any) {
                rect.set(l, t, r, b);
                any = true;
            } else {
                rect.union(l, t, r, b);
            }
        }
        if (!any) return;
        float pad = 15 * density;
        // The band can only draw inside the grid, and the first and last dock tiles sit 12dp in from its
        // edges: a full 14dp at the sides sliced the rounded ends flat (#454). Keep the sides, with the
        // 1dp edge line, inside the grid; the top and bottom have room.
        // 22dp at the sides (the grid's 10dp padding makes room): a focused first or last tile grows about 7dp
        // outwards and still keeps about the band's top margin from its rounded end.
        float sidePad = 22 * density;
        float side = stage ? 24 * density
                : Math.max(0f, Math.min(sidePad, Math.min(rect.left, parent.getWidth() - rect.right) - density));
        float radius = AppAdapter.cornerRadius(cardWidth, density);
        if (evenPadding) {
            // The same padding on all four sides, so the band's corners are concentric with the tiles' everywhere.
            int inner = parent.getWidth() - parent.getPaddingLeft() - parent.getPaddingRight();
            // A single row's tiles can run off the screen, so only its top limits the padding; its ends are clamped below.
            float room = (singleRow ? rect.top : Math.min(rect.top, Math.min(rect.left, parent.getWidth() - rect.right))) - density;
            float even = evenPaddingPx(inner, dockSize, cardWidth, room);
            rect.inset(-even, -even);
            radius = radiusPx(radius, even);
        } else {
            // dock_even_padding off: the design's band, with its fixed 31 dp corners.
            rect.inset(singleRow ? -sidePad : -side, -pad);
            radius = 31 * density;
        }
        if (singleRow) {
            // Tiles past the screen's edge: the band stops at the grid's edge with its rounded end instead of being
            // sliced square there.
            rect.left = Math.max(rect.left, density);
            rect.right = Math.min(rect.right, parent.getWidth() - density);
        }
        rect.bottom += namesRoom;
        if (lightGlass && (rect.top != shaderTop || rect.bottom != shaderBottom)) {
            // The pills' glass (pill_bg: white, 18% fading to 8%), a little fainter over this much larger area.
            band.setShader(new LinearGradient(0, rect.top, 0, rect.bottom, 0x24FFFFFF, 0x0DFFFFFF,
                    Shader.TileMode.CLAMP));
            shaderTop = rect.top;
            shaderBottom = rect.bottom;
        }
        if (!lightGlass && (rect.top != edgeTop)) {
            // The brighter specular line fades into the rim over the top third of the band.
            edge.setShader(new LinearGradient(0, rect.top, 0, rect.top + rect.height() * 0.3f, SPECULAR, RIM,
                    Shader.TileMode.CLAMP));
            edgeTop = rect.top;
        }
        if (editing) {
            // Edit mode (screens 23 to 26): a faint amber field inside a dashed amber border.
            c.drawRoundRect(rect, radius, radius, editFill);
            c.drawRoundRect(rect, radius, radius, editEdge);
            return;
        }
        if (washBitmap != null) {
            c.drawRoundRect(rect, radius, radius, wash);
        } else {
            c.drawRoundRect(rect, radius, radius, band);
        }
        c.drawRoundRect(rect, radius, radius, edge);
    }

    /** Edit mode on or off: the amber band, and the numbered places drawn over the dock tiles. */
    void setEditing(boolean value) {
        editing = value;
    }

    /** Numbered amber badges at the dock places' top left corners while editing, over the tiles. */
    @Override
    public void onDrawOver(@NonNull Canvas c, @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
        if (badgeText.getTypeface() == null) badgeText.setTypeface(UiFont.get(parent.getContext(), R.string.font_bold));
        if (!editing) return;
        float r = 11 * density, inset = 6 * density;
        for (int i = 0; i < parent.getChildCount(); i++) {
            View child = parent.getChildAt(i);
            int pos = parent.getChildAdapterPosition(child);
            if (pos < 0 || pos >= dockSize) continue;
            RecyclerView.ViewHolder vh = parent.getChildViewHolder(child);
            View card = vh instanceof AppAdapter.Holder ? ((AppAdapter.Holder) vh).card : null;
            if (card == null || card.getVisibility() != View.VISIBLE) continue;
            // The badge rides on the tile as it lifts and grows.
            float cx = child.getLeft() + card.getLeft() + card.getWidth() / 2f, cy = child.getTop() + card.getTop()
                    + card.getHeight() / 2f + card.getTranslationY() + child.getTranslationY();
            float x = cx - card.getWidth() * card.getScaleX() / 2f + inset + r, y = cy - card.getHeight() * card.getScaleY() / 2f + inset + r;
            c.drawCircle(x, y, r, badge);
            c.drawText(NUMBERS[Math.min(pos, NUMBERS.length - 1)], x, y - (badgeText.descent() + badgeText.ascent()) / 2f, badgeText);
        }
    }
}
