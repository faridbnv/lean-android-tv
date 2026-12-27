package com.gathin.tvhome;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Outline;
import android.graphics.drawable.BitmapDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Concept B's hero: the focused suggestion's title and source at the top left, beside its artwork, which stands at the
 * top right and fades into a dark colour of its own; all one picture (HeroScrim.compose). Two backdrops crossfade on
 * alpha alone, with no blur and no offscreen layer. Square art stands at its own size beside a wash of itself.
 */
final class ForYouHero {
    private static final int FADE_MS = 380;
    /** The square art (dp): its size, its right edge (the capsule's), its top (clear of the date line), its shadow room. */
    private static final int SQUARE = 184, SQUARE_RIGHT = 914, SQUARE_TOP = 96, SQUARE_SHADOW = 24;
    /** Room (dp) each title line keeps around its text for its shadow. */
    private static final int TITLE_SHADOW = 14, META_SHADOW = 8;
    /** The text column (dp): it ends where the art has faded in enough to be seen. */
    private static final int TEXT_W = 400;
    private final Context context;
    private final float density;
    private final boolean animate;
    private final ImageView[] backdrops = new ImageView[2];
    private final ImageView square;
    private final FrameLayout root;
    /** The root's black, painted only while no opaque picture covers the whole screen. */
    private final android.graphics.drawable.Drawable black = new android.graphics.drawable.ColorDrawable(0xFF000000);
    private final LinearLayout text;
    private final TextView title, meta;
    /** Softened washes by item, for square art and the dock band's frost: about 5 KB each, at most the row's 12. */
    private final Map<String, Bitmap> washes = new LinkedHashMap<String, Bitmap>(16, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Bitmap> eldest) { return size() > 12; }
    };
    private int front;
    /** The scrimmed copy each backdrop shows when its picture is shared (a thumbnail, a wash): the hero's own, freed with it. */
    private final Bitmap[] copies = new Bitmap[2];
    private Bitmap shownArt;
    /** The item the title stands for, and the item the shown picture belongs to: they differ until its art arrives. */
    private String shownKey, artKey;
    private boolean visible = true, titleRoom = true, squareShown, shownSquare;
    /** The shown key is a suggestion with a title; false for a background picture alone (showBackground). */
    private boolean titled;

    ForYouHero(Context context, FrameLayout root, boolean animate, int titleLines) {
        this.context = context;
        this.animate = animate;
        this.root = root;
        density = context.getResources().getDisplayMetrics().density;
        // Just above the sky and under everything else: the grid, its band and the row draw over it. After the sky by
        // name, not by index: a theme's wallpaper is added under the sky at index 0.
        int at = root.indexOfChild(root.findViewById(R.id.sky)) + 1;
        for (int i = 0; i < 2; i++) {
            ImageView backdrop = new ImageView(context);
            backdrop.setScaleType(ImageView.ScaleType.CENTER_CROP);
            backdrop.setAlpha(0f);
            backdrop.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            root.addView(backdrop, at++, new FrameLayout.LayoutParams(-1, -1));
            backdrops[i] = backdrop;
        }
        // Square art (podcasts, music) as a raised tile on the right, under the capsule's date line. Its elevation
        // gives the shadow, so it sits in a box of its own: a raised direct child of the root would be drawn above
        // every later sibling (the control panel, the capsule, the edit stage). The box clips with room for the shadow.
        square = new ImageView(context);
        square.setScaleType(ImageView.ScaleType.CENTER_CROP);
        square.setAlpha(0f);
        square.setElevation(dp(12));
        square.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(13));
            }
        });
        square.setClipToOutline(true);
        FrameLayout squareBox = new FrameLayout(context);
        FrameLayout.LayoutParams sp = new FrameLayout.LayoutParams(dp(SQUARE), dp(SQUARE));
        sp.leftMargin = dp(SQUARE_SHADOW);
        sp.topMargin = dp(SQUARE_SHADOW);
        squareBox.addView(square, sp);
        FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(dp(SQUARE + 2 * SQUARE_SHADOW), dp(SQUARE + 3 * SQUARE_SHADOW));
        bp.leftMargin = dp(SQUARE_RIGHT - SQUARE - SQUARE_SHADOW);
        bp.topMargin = dp(SQUARE_TOP - SQUARE_SHADOW);
        root.addView(squareBox, at++, bp);

        // The scrims are painted into the picture itself (HeroScrim), not layered over the screen.

        text = new LinearLayout(context);
        text.setOrientation(LinearLayout.VERTICAL);
        title = new TextView(context);
        title.setTypeface(UiFont.get(context, R.string.font_bold));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 30);
        title.setLetterSpacing(-0.02f);
        title.setTextColor(0xFFFFFFFF);
        title.setMaxLines(titleLines);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
        // Each line's padding holds its own shadow: a view is clipped at its bounds, which cut a soft shadow into a
        // visible rectangle over light pictures. Margins below take the padding back, so the text stays in place.
        title.setShadowLayer(dp(13), 0, dp(1), 0x80000000);
        title.setPadding(dp(TITLE_SHADOW), dp(TITLE_SHADOW), dp(TITLE_SHADOW), dp(TITLE_SHADOW));
        title.setMaxWidth(dp(TEXT_W + 2 * TITLE_SHADOW));
        meta = new TextView(context);
        meta.setTypeface(UiFont.get(context, R.string.font_medium));
        meta.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        meta.setTextColor(0xE0FFFFFF);
        meta.setSingleLine(true);
        meta.setEllipsize(TextUtils.TruncateAt.END);
        meta.setShadowLayer(dp(7), 0, dp(1), 0x99000000);
        meta.setPadding(dp(META_SHADOW), dp(META_SHADOW), dp(META_SHADOW), dp(META_SHADOW));
        meta.setMaxWidth(dp(TEXT_W + 2 * META_SHADOW));
        text.addView(title, new LinearLayout.LayoutParams(-2, -2));
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(-2, -2);
        mp.topMargin = dp(5 - TITLE_SHADOW - META_SHADOW);
        mp.leftMargin = dp(TITLE_SHADOW - META_SHADOW);   // the lines' text edges stay aligned
        mp.rightMargin = dp(TITLE_SHADOW - META_SHADOW);
        text.addView(meta, mp);
        text.setAlpha(0f);
        // Drawn once into a texture of its own size (about 1 MB): each letter's soft shadow is a square overlapping its
        // neighbours', which painted the title's area four times or more on every frame of a crossfade.
        text.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        text.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(-2, -2);
        tp.leftMargin = dp(46 - TITLE_SHADOW);
        tp.topMargin = dp(46 - TITLE_SHADOW);
        root.addView(text, at, tp);
    }

    /** The suggestion the hero stands for: its title and source change at once; its picture follows in showArt. */
    void show(ShelfPicker.Item item, String source) {
        String key = item == null ? null : item.key();
        if (item != null) {
            boolean rtl = startsRightToLeft(item.title);
            title.setGravity(rtl ? Gravity.RIGHT : Gravity.LEFT);
            meta.setGravity(rtl ? Gravity.RIGHT : Gravity.LEFT);
            text.setGravity(rtl ? Gravity.RIGHT : Gravity.LEFT);
            // The design's -0.02 em tracking is for Latin; it would pull joined Persian letters apart.
            title.setLetterSpacing(rtl ? 0f : -0.02f);
            // Inter's natural 1.21 em to the design's 1.2; Vazirmatn's 1.56 em leaves a title's lines falling apart.
            title.setLineSpacing(0f, rtl ? 0.8f : 0.99f);
            if (!TextUtils.equals(title.getText(), item.title)) title.setText(item.title);
            String length = item.progress.isEmpty() ? SourceCatalog.length(item.length) : item.progress;
            String line = source + " · " + item.reason + (length.isEmpty() ? "" : " · " + length);
            if (!TextUtils.equals(meta.getText(), line)) meta.setText(line);
        }
        titled = item != null;
        if (!TextUtils.equals(key, shownKey)) {
            shownKey = key;
            shownSquare = item != null && item.square;
            if (key == null) showPicture(null, false);
        }
        applyVisibility();
    }

    /**
     * No suggestion to stand for (For you off or empty): a picture alone behind Home, with its scrims already painted
     * in and no title, through the same backdrops, crossfade and frost as suggestion art. Null leaves the soft sky.
     */
    void showBackground(String key, Bitmap picture) {
        titled = false;
        if (!TextUtils.equals(key, shownKey)) {
            shownKey = key;
            shownSquare = false;
        }
        showPicture(picture, true);
        applyVisibility();
    }

    /**
     * The picture for the item whose title shows; one for any other item (a download that finished late) is ignored,
     * so a picture can never sit under another item's title. Null leaves the soft sky.
     */
    void showArt(String key, Bitmap art, boolean scrimmed) {
        if (key == null || !key.equals(shownKey)) return;
        showPicture(art, scrimmed);
    }

    /** scrimmed: the picture is ready to show as it is (HeroImages makes the stage or the scrims of what it decodes). */
    private void showPicture(Bitmap art, boolean scrimmed) {
        if (art == shownArt) return;
        shownArt = art;
        artKey = art == null ? null : shownKey;
        cover(false);
        boolean isSquare = shownSquare && art != null;
        if (art == null) {
            release(0);
            release(1);
        } else {
            // The hidden backdrop takes the new picture; the two cross over. Neither changes its place among the
            // root's children, so both stay under the grid.
            int slot = 1 - front;
            ImageView next = backdrops[slot];
            next.animate().cancel();
            next.setScaleType(isSquare ? ImageView.ScaleType.FIT_XY : ImageView.ScaleType.CENTER_CROP);
            // A card's thumbnail gets a small stage of its own, and square art a scrimmed copy of its wash; at 384x216
            // or less that costs a few milliseconds, once per first visit.
            Bitmap shown = isSquare ? HeroScrim.copy(wash(shownKey, art)) : scrimmed ? art : HeroScrim.preview(art);
            if (!isSquare) wash(shownKey, shown);   // the band's frost follows what is behind it
            freeCopy(slot);
            copies[slot] = shown == art ? null : shown;
            next.setImageBitmap(shown);
            // The lower backdrop is solid for the whole crossfade and only the upper one fades, in or out: no dip towards
            // black halfway, and two full-screen paints a frame instead of three (black and two see-through pictures).
            boolean solidBelow = visible && backdrops[1 - slot].getAlpha() > 0f;
            next.setAlpha(slot == 0 && solidBelow ? 1f : 0f);
            front = slot;
            if (slot == 1) cover(solidBelow && backdrops[0].getAlpha() == 1f);
            if (visible) fadeIn(next);
            if (slot == 0 || !visible) release(1 - slot);   // else once the new one covers it (fadeIn)
        }
        squareShown = isSquare;
        if (isSquare) square.setImageBitmap(art);
        fade(square, isSquare && visible ? 1f : 0f);
    }

    /**
     * The softened copy of the shown picture, for the dock band's frost; null with no picture. The picture's own, not
     * the titled item's: on a first visit the title changes before the picture does, and the band kept losing its frost.
     */
    Bitmap wash() {
        return artKey == null ? null : washes.get(artKey);
    }

    /** Lower apps or the editor hide the whole hero; the dock and the row bring it back. */
    void setVisible(boolean value) {
        if (visible == value) return;
        visible = value;
        cover(false);
        if (value && shownArt != null) fadeIn(backdrops[front]); else fade(backdrops[front], 0f);
        release(1 - front);
        fade(square, value && squareShown ? 1f : 0f);
        applyVisibility();
    }

    /** A row woken up so tall that it reaches the title hides the title (never the case at 5 columns, 1 row). */
    void setTitleRoom(boolean value) {
        if (titleRoom == value) return;
        titleRoom = value;
        applyVisibility();
    }

    private void applyVisibility() {
        boolean on = visible && titleRoom && shownKey != null && titled;
        fade(text, on ? 1f : 0f);
    }

    private Bitmap wash(String key, Bitmap art) {
        Bitmap wash = washes.get(key);
        if (wash == null) {
            wash = HeroArt.from(new BitmapDrawable(context.getResources(), art));
            if (wash != null) washes.put(key, wash);
        }
        return wash;
    }

    /** Home stopped: only the shown picture's wash stays (the band's frost uses it); the others are made again. */
    void keepShownWash() {
        washes.keySet().retainAll(java.util.Collections.singleton(artKey));
    }

    /** Home is out of sight and memory is short: the pictures go, the title stays; showArt brings them back. */
    void trim() {
        for (int i = 0; i < backdrops.length; i++) {
            backdrops[i].animate().cancel();
            backdrops[i].setAlpha(0f);
            backdrops[i].setImageDrawable(null);
            freeCopy(i);
        }
        square.animate().cancel();
        square.setAlpha(0f);
        square.setImageDrawable(null);
        washes.clear();
        shownArt = null;
        squareShown = false;
        cover(false);
    }

    /** With an opaque picture over the whole screen the black under it is never seen: it is not painted then. */
    private void cover(boolean covered) {
        android.graphics.drawable.Drawable want = covered ? null : black;
        if (root.getBackground() != want) root.setBackground(want);
    }

    /** A backdrop fading in; once it is fully there it covers the screen, so the black under it can go. */
    private void fadeIn(ImageView view) {
        view.animate().cancel();
        Runnable covered = () -> {
            if (!visible || shownArt == null || backdrops[front] != view) return;
            cover(true);
            if (front == 1) { backdrops[0].setAlpha(0f); release(0); }
        };
        if (!animate || view.getAlpha() == 1f) { view.setAlpha(1f); covered.run(); return; }
        view.animate().alpha(1f).setStartDelay(0).setDuration(FADE_MS).withEndAction(covered).start();
    }

    /** Fades a backdrop out and then lets go of its picture: a hero-sized bitmap is never kept for nothing. */
    private void release(int slot) {
        ImageView view = backdrops[slot];
        view.animate().cancel();
        Runnable drop = () -> { view.setImageDrawable(null); freeCopy(slot); };
        if (!animate || view.getAlpha() == 0f) { view.setAlpha(0f); drop.run(); return; }
        view.animate().alpha(0f).setStartDelay(0).setDuration(FADE_MS).withEndAction(drop).start();
    }

    /**
     * Frees a backdrop's scrimmed copy now rather than whenever the garbage collector runs: its pixels are native
     * memory. Half a second later, so no frame still being drawn can reach it.
     */
    private void freeCopy(int slot) {
        Bitmap copy = copies[slot];
        copies[slot] = null;
        if (copy != null) root.postDelayed(() -> { if (!showing(copy)) copy.recycle(); }, 500);
    }

    /** Whether a picture is on screen (or about to be): HeroImages only frees what is not. */
    boolean showing(Bitmap bitmap) {
        if (bitmap == null) return false;
        if (bitmap == shownArt) return true;
        for (ImageView view : new ImageView[]{backdrops[0], backdrops[1], square}) {
            android.graphics.drawable.Drawable d = view.getDrawable();
            if (d instanceof BitmapDrawable && ((BitmapDrawable) d).getBitmap() == bitmap) return true;
        }
        return false;
    }

    /**
     * Pictures fade with no offscreen layer: each is one drawable, so alpha is applied as it is drawn. A
     * layer meant an extra full-screen pass and an 8 MB texture per fade on a 1080p TV.
     */
    private void fade(View view, float alpha) {
        view.animate().cancel();
        if (view.getAlpha() == alpha) return;
        if (!animate) { view.setAlpha(alpha); return; }
        view.animate().alpha(alpha).setStartDelay(0).setDuration(view == text ? 250 : FADE_MS).start();
    }

    /** The first letter that has a direction decides: Persian and Arabic titles align right. */
    static boolean startsRightToLeft(String text) {
        for (int i = 0; i < text.length(); i++) {
            byte direction = Character.getDirectionality(text.charAt(i));
            if (direction == Character.DIRECTIONALITY_RIGHT_TO_LEFT || direction == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC) return true;
            if (direction == Character.DIRECTIONALITY_LEFT_TO_RIGHT) return false;
        }
        return false;
    }
    private int dp(float value) {
        return Math.round(value * density);
    }
}
