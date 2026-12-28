package com.gathin.tvhome;

import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.database.ContentObserver;
import android.graphics.Bitmap;
import android.graphics.Outline;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Handler;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Concept B's For you row: a heading with group dots and the Choose apps button (sources), then the cards (art only), standing 15dp above
 * the dock band. The focused suggestion fills the hero (ForYouHero). The row rests smaller and grows to full size
 * while a card or Sources has focus, from its bottom-left corner, so the dock never moves. AppAdapter positions
 * never change.
 */
final class ForYouShelf extends LinearLayout {
    interface Host { void dock(); void panel(); void focused(); void changed(); void wash(android.graphics.Bitmap soft); }
    private static final Interpolator FOCUS_CURVE = new PathInterpolator(.2f, .9f, .25f, 1.12f);
    private static final Interpolator ROW_CURVE = new PathInterpolator(.2f, .8f, .2f, 1f);
    private static final float CARD_FOCUS = 1.08f, CARD_PRESSED = 1.03f, PILL_FOCUS = 1.10f, PILL_PRESSED = 1.04f;
    /** Room (dp) a clipping box leaves around what it holds: the heading's shadow, its growth, the cards' shadows. */
    private static final int HEAD_SHADOW = 9, HEAD_GROWTH = 10, CARD_ROOM_SIDE = 24, CARD_ROOM_TOP = 16, CARD_ROOM_BOTTOM = 40;
    /** Room (dp) the row keeps above the heading: its shadow and growth reach HEAD_SHADOW + HEAD_GROWTH up. */
    private static final int ROW_ROOM_TOP = HEAD_SHADOW + HEAD_GROWTH;
    private final Context context;
    private final Handler main;
    private final Host host;
    private final int columns, rowsBelowDock, perRow;
    private final boolean animate;
    private final ShelfImages images;
    /** The focused suggestion at hero size; the cards keep the small copies in images. */
    private final HeroImages heroImages;
    private final ForYouHero hero;
    private final java.util.concurrent.ThreadPoolExecutor reader = new java.util.concurrent.ThreadPoolExecutor(1, 1, 15,
            java.util.concurrent.TimeUnit.SECONDS, new java.util.concurrent.ArrayBlockingQueue<>(1),
            new java.util.concurrent.ThreadPoolExecutor.DiscardOldestPolicy());
    private final TextView sources, empty;
    private final LinearLayout header, dots, strip;
    private final FrameLayout[] cards;
    private final ImageView[] art;
    private final TileRing[] rings;
    private final GradientDrawable[] sheens;
    private final float restScale, wakeScale, liftZ;
    private List<ShelfPicker.Item> items = new ArrayList<>();
    private ShelfReader.Result data = new ShelfReader.Result(new ArrayList<>(), new ArrayList<>(), "");
    private int page, index, generation;
    private boolean active, reading, dirty = true, editing, closed, awake, lowered;
    /** The row's list has to be picked again on the next start: an item was opened, or a read came in unshown. */
    private boolean pickAgain;
    /** One for the process, so Home rebuilt after a change in Launcher settings keeps the same suggestions. */
    private static ShelfTurns turns;
    /** The provider's changes are followed for as long as For you is on, also behind another app (see watch). */
    private boolean watching;
    /** Without any change announced, the listings are read again after this long all the same. */
    private static final long READ_AGAIN_MS = 30 * 60_000;
    private boolean refreshAgain, forceNext;
    private long lastRead;
    /** The apps page was asked for before the listings or the apps' icons were read: it opens when both are there. */
    private boolean sourcesWanted, iconsLoading;
    /** The icons for the apps page, read while its button has focus (200 ms on the TCL), kept until Home is left. */
    private Map<String, android.graphics.drawable.Drawable> icons;
    private Dialog dialog;
    private GlassMenu menu;
    /** Appearance → Wallpaper: only Suggestions and photos puts the suggestion's picture behind the hero. */
    private boolean heroArt = true;
    /** The owner's wallpaper style (HomeChoices), for HomeBackground. */
    private String style = HomeChoices.ART;
    /** The screensaver's newest cached photo, looked up on each start: Home's background when it has nothing to suggest. */
    private java.io.File photo;
    private final ContentObserver observer;

    ForYouShelf(Context c, FrameLayout root, int columns, int rowsBelowDock, boolean animate, Handler handler, Host host) {
        super(c); context = c; this.columns = columns; this.rowsBelowDock = rowsBelowDock; this.animate = animate;
        main = handler; this.host = host;
        perRow = ShelfReader.perRow(c);
        if (turns == null) turns = new ShelfTurns(ShelfReader.prefs(c).getString(ShelfReader.SEEN, ""), SystemClock.elapsedRealtime());
        restScale = HomeGeometry.restScale(perRow, columns, rowsBelowDock);
        wakeScale = HomeGeometry.wakeScale(perRow, columns, rowsBelowDock);
        liftZ = getResources().getDimension(R.dimen.tile_lift_z);
        setOrientation(VERTICAL); setClipChildren(false); setClipToPadding(false); setVisibility(INVISIBLE);
        images = new ShelfImages(c, handler); reader.allowCoreThreadTimeOut(true);
        // A thumbnail arriving only matters to the hero when it is the hero's own item (see showHero).
        images.setOnLoaded(key -> { if (!items.isEmpty() && key.equals(ShelfImages.key(items.get(Math.min(index, items.size() - 1))))) showHero(); });
        // Two cards a row reach higher when awake: a third title line would touch them.
        hero = new ForYouHero(c, root, animate, perRow == 2 ? 2 : 3);
        heroImages = new HeroImages(c, handler, hero::showing);

        header = new LinearLayout(c); header.setGravity(Gravity.CENTER_VERTICAL); header.setClipChildren(false);
        TextView heading = label("For you", 17, 0xFFFFFFFF, R.string.font_semibold);
        // Its padding holds its shadow (a view's bounds cut it into a box); the negative margins take the room back.
        heading.setShadowLayer(dp(7), 0, dp(1), 0x99000000);
        heading.setPadding(dp(HEAD_SHADOW), dp(HEAD_SHADOW), dp(HEAD_SHADOW), dp(HEAD_SHADOW));
        LayoutParams headingParams = new LayoutParams(-2, dp(22 + 2 * HEAD_SHADOW));
        headingParams.setMargins(-dp(HEAD_SHADOW), -dp(HEAD_SHADOW), -dp(HEAD_SHADOW), -dp(HEAD_SHADOW));
        header.addView(heading, headingParams);
        dots = new LinearLayout(c); dots.setGravity(Gravity.CENTER_VERTICAL);
        LayoutParams dotsParams = new LayoutParams(-2, dp(22)); dotsParams.leftMargin = dp(12);
        header.addView(dots, dotsParams);
        // Last in the heading: an icon at rest, it says what it does while it has focus, and that moves nothing else.
        sources = label("", 13.5f, 0xFFFFFFFF, R.string.font_medium);
        android.graphics.drawable.Drawable icon = c.getDrawable(R.drawable.ic_tune); icon.setBounds(0, 0, dp(14), dp(14));
        sources.setCompoundDrawables(icon, null, null, null); sources.setCompoundDrawableTintList(pillText());
        sources.setFocusable(true); sources.setClickable(true); nameSources(false);
        sources.setBackground(pillBackground()); sources.setTextColor(pillText());
        sources.setContentDescription(c.getString(R.string.sources_button)); sources.setOnClickListener(v -> showSources());
        sources.setOnFocusChangeListener((v, focus) -> {
            if (focus) { host.focused(); loadIcons(); }
            nameSources(focus); grow(v, focus ? PILL_FOCUS : 1f, 160);
        });
        sources.setOnKeyListener((v, code, event) -> {
            if (isSelect(code)) { press(v, event, PILL_PRESSED, PILL_FOCUS); return false; }
            if (event.getAction() != KeyEvent.ACTION_DOWN) return false;
            if (code == KeyEvent.KEYCODE_DPAD_DOWN) { if (items.isEmpty()) host.dock(); else focus(index); return true; }
            if (code == KeyEvent.KEYCODE_DPAD_UP) { host.panel(); return true; }
            return code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT;
        });
        LayoutParams sp = new LayoutParams(-2, dp(22)); sp.leftMargin = dp(9);
        header.addView(sources, sp);
        // The heading scales on every move between the dock and the row (setAwake), so it sits in a box that clips: a
        // scaling child of a non-clipping parent repaints the whole screen. The header's own padding holds the text
        // shadow and the pill's focus growth, since it becomes a layer (setAwake) and a layer clips at its bounds; the
        // box adds room above for the growth and runs the row's width. Negative margins keep the text where it was.
        header.setPadding(dp(HEAD_SHADOW), dp(HEAD_SHADOW), dp(HEAD_SHADOW), dp(HEAD_SHADOW)); header.setClipToPadding(false);
        FrameLayout headBox = new FrameLayout(c);
        FrameLayout.LayoutParams inBox = new FrameLayout.LayoutParams(-2, dp(22 + 2 * HEAD_SHADOW));
        inBox.topMargin = dp(HEAD_GROWTH);
        headBox.addView(header, inBox);
        LayoutParams hp = new LayoutParams(-1, dp(22 + 2 * HEAD_SHADOW + HEAD_GROWTH));
        hp.leftMargin = -dp(HEAD_SHADOW); hp.rightMargin = -dp(HEAD_SHADOW);
        hp.topMargin = -dp(HEAD_SHADOW + HEAD_GROWTH); hp.bottomMargin = dp(HomeGeometry.ROW_HEAD - 22 - HEAD_SHADOW);
        addView(headBox, hp);

        int cw = Math.round(dp(HomeGeometry.cardWidth(perRow))), ch = Math.round(dp(HomeGeometry.cardHeight(perRow)));
        strip = new LinearLayout(c); strip.setOrientation(HORIZONTAL);
        cards = new FrameLayout[perRow]; art = new ImageView[perRow]; rings = new TileRing[perRow]; sheens = new GradientDrawable[perRow];
        for (int i = 0; i < perRow; i++) {
            final int slot = i;
            FrameLayout card = new FrameLayout(c); card.setFocusable(true); card.setClickable(true);
            card.setBackgroundColor(0xFF17191E);
            card.setOutlineProvider(new ViewOutlineProvider() {
                @Override public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(7));
                }
            });
            // No resting elevation: the design shadows a card only while it has focus (translationZ below), and four
            // resting shadows were drawn on every frame the row redrew.
            card.setClipToOutline(true);
            art[i] = new ImageView(c);
            card.addView(art[i], new FrameLayout.LayoutParams(-1, -1));
            // A faint diagonal sheen, brighter with focus, under the white ring.
            sheens[i] = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0x1FFFFFFF, 0x00FFFFFF, 0x00FFFFFF});
            rings[i] = new TileRing(getResources(), dp(7));
            card.setForeground(new LayerDrawable(new android.graphics.drawable.Drawable[]{sheens[i], rings[i]}));
            card.setOnClickListener(v -> open(page * perRow + slot));
            card.setOnLongClickListener(v -> { itemMenu(page * perRow + slot); return true; });
            card.setOnFocusChangeListener((v, focus) -> {
                rings[slot].set(focus, false);
                sheens[slot].setColors(new int[]{focus ? 0x4DFFFFFF : 0x1FFFFFFF, 0x00FFFFFF, 0x00FFFFFF});
                grow(v, focus ? CARD_FOCUS : 1f, focus ? 200 : 170);
                v.animate().translationZ(focus ? liftZ : 0f);
                if (focus) { index = page * perRow + slot; host.focused(); showHero(); }
            });
            card.setOnKeyListener((v, code, event) -> {
                if (isSelect(code)) { press(v, event, CARD_PRESSED, CARD_FOCUS); return false; }
                if (event.getAction() != KeyEvent.ACTION_DOWN) return false;
                if (code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT) {
                    int to = index + (code == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1);
                    if (to >= 0 && to < items.size()) focus(to); return true;
                }
                if (code == KeyEvent.KEYCODE_DPAD_UP) { sources.requestFocus(); return true; }
                if (code == KeyEvent.KEYCODE_DPAD_DOWN) { host.dock(); return true; }
                if (code == KeyEvent.KEYCODE_MENU) { itemMenu(index); return true; }
                return false;
            });
            LayoutParams cp = new LayoutParams(cw, ch); if (i > 0) cp.leftMargin = Math.round(dp(HomeGeometry.cardGap()));
            strip.addView(card, cp); cards[i] = card;
        }
        // The strip clips (a scaling card in a non-clipping parent repaints the whole screen), with room on every side
        // for a focused card's growth (1.08) and its lift shadow, which falls mostly below and spreads about 20dp.
        // Negative margins on both sides keep the cards in place and let the strip measure wider than the row.
        strip.setClipToPadding(false);
        strip.setPadding(dp(CARD_ROOM_SIDE), dp(CARD_ROOM_TOP), dp(CARD_ROOM_SIDE), dp(CARD_ROOM_BOTTOM));
        FrameLayout body = new FrameLayout(c); body.setClipChildren(false);
        FrameLayout.LayoutParams stripBox = new FrameLayout.LayoutParams(-2, ch + dp(CARD_ROOM_TOP + CARD_ROOM_BOTTOM));
        stripBox.leftMargin = -dp(CARD_ROOM_SIDE); stripBox.rightMargin = -dp(CARD_ROOM_SIDE);
        stripBox.topMargin = -dp(CARD_ROOM_TOP);
        body.addView(strip, stripBox);
        empty = label("No suggestions yet. Choose the apps they come from above.", 16, 0xE6FFFFFF, R.string.font_regular);
        empty.setShadowLayer(dp(7), 0, dp(1), 0x99000000);
        FrameLayout.LayoutParams ep = new FrameLayout.LayoutParams(-2, -2); ep.topMargin = dp(5);
        body.addView(empty, ep);
        addView(body, new LayoutParams(-2, ch));

        // Fixed on the screen: the row stands on the band, and both are placed by HomeGeometry, not by the grid. Home's
        // root clips the row at its own bounds, so they include the room the boxes above leave for shadows and focus
        // growth; the padding and the margins take it back, and the pivot stays the row's bottom-left corner.
        int rowH = Math.round(dp(HomeGeometry.rowHeight(perRow)));
        setPadding(dp(CARD_ROOM_SIDE), dp(ROW_ROOM_TOP), dp(CARD_ROOM_SIDE), dp(CARD_ROOM_BOTTOM));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Math.round(dp(662)) + dp(2 * CARD_ROOM_SIDE),
                rowH + dp(ROW_ROOM_TOP + CARD_ROOM_BOTTOM));
        lp.leftMargin = Math.round(dp(HomeGeometry.MARGIN)) - dp(CARD_ROOM_SIDE);
        lp.topMargin = Math.round(dp(HomeGeometry.rowBottom(columns, rowsBelowDock))) - rowH - dp(ROW_ROOM_TOP);
        root.addView(this, lp);
        setPivotX(dp(CARD_ROOM_SIDE)); setPivotY(dp(ROW_ROOM_TOP) + rowH);
        header.setPivotX(dp(HEAD_SHADOW)); header.setPivotY(dp(HEAD_SHADOW + 22));   // the text's bottom-left corner
        setScaleX(restScale); setScaleY(restScale);
        float headingScale = HomeGeometry.headingScale(false, restScale);
        header.setScaleX(headingScale); header.setScaleY(headingScale);
        getViewTreeObserver().addOnGlobalFocusChangeListener((before, now) -> {
            setAwake(hasFocus());
            // A new list that waited while the owner was in the row.
            if (pickAgain && !hasFocus()) main.post(() -> { if (active && pickAgain && !hasFocus()) apply(false); });
        });
        // A publisher changed its rows: read again once they settle (apps write many rows in a burst), never by polling.
        observer = new ContentObserver(main) { @Override public void onChange(boolean selfChange) { reread(); } };
        apply(false);
    }
    boolean engaged() { return ShelfReader.enabled(context) && !editing; }
    /** Home pressed with Home in front: what is open over the row closes first (the menu's dismiss focuses the card). */
    void home() {
        if (dialog != null) dialog.dismiss();
        GlassMenu open = menu; menu = null;   // detached first: its dismiss would focus the card, and Home goes to the dock
        if (open != null) open.dismiss();
        index = 0; page = 0; bind();
    }
    void editing(boolean value) {
        editing = value; place(); host.changed();
    }
    /** Lower apps have focus: the dock has risen over the row's place, so the row and the hero step aside. */
    void lowered(boolean value) {
        if (lowered == value) return;
        lowered = value; place();
    }
    void place() {
        boolean on = engaged();
        setVisibility(on ? VISIBLE : GONE);
        animate().alpha(on && !lowered ? 1f : 0f).setDuration(animate ? 200 : 0).start();
        // The hero's backdrop also carries the daily photo when For you is off, so only editing and the lower apps hide it.
        boolean backdrop = !editing && !lowered && (on || showsPhoto());
        hero.setVisible(backdrop);
        host.wash(backdrop ? hero.wash() : null);
    }

    /** Home shows the daily photo instead of suggestion art (For you off or empty, default style, a photo cached). */
    boolean showsPhoto() {
        return !editing && HomeBackground.pick(style, ShelfReader.enabled(context), !items.isEmpty(), false,
                photo != null) == HomeBackground.Kind.PHOTO;
    }

    private java.io.File newestPhoto() {
        java.util.List<java.io.File> photos = heroArt ? DailyPhotos.photos(context) : null;
        return photos == null || photos.isEmpty() ? null : photos.get(0);
    }

    private void showPhoto() {
        if (!showsPhoto()) { hero.show(null, ""); host.wash(null); return; }
        java.io.File file = photo;
        String key = "photo:" + file.getName();
        heroImages.background(file, picture -> {
            if (!showsPhoto() || !file.equals(photo)) return;   // suggestions arrived, or another photo was picked
            hero.showBackground(key, picture);
            host.wash(lowered || editing ? null : hero.wash());
        });
    }
    void start() {
        if (active || closed) return; active = true;
        photo = newestPhoto();   // each time Home starts: the screensaver may have cached a newer one
        if (!engaged()) {
            if (!ShelfReader.enabled(context)) { images.clearDisk(); heroImages.clearDisk(); watch(false); }
            showPhoto(); place(); return;
        }
        watch(true);
        // The same list as when Home was left, unless the trip changed it or the next suggestions are due. With changed
        // listings about to be read, those bring the next ones, so the row changes once and not twice.
        if (pickAgain || !dirty && turns.due(SystemClock.elapsedRealtime())) apply(false); else { bind(); place(); }
        if (dirty || SystemClock.elapsedRealtime() - lastRead > READ_AGAIN_MS || items.isEmpty()) refresh();
    }
    /**
     * Follows the shared listings. Behind another app a change only sets a flag, read on Home's return: before, changes
     * made there went unseen, and every return after two minutes read everything again just in case.
     */
    private void watch(boolean on) {
        if (watching == on) return;
        try {
            if (on) context.getContentResolver().registerContentObserver(android.net.Uri.parse("content://android.media.tv"), true, observer);
            else context.getContentResolver().unregisterContentObserver(observer);
            watching = on;
        } catch (RuntimeException ignored) { }
    }
    /** An app was installed, updated or removed: its label and banner are read again too. */
    void stale() {
        names.clear();
        banners.clear();
        icons = null;
        reread();
    }
    /** The shared listings changed: discovery runs again, now if Home shows, else on its return. */
    private void reread() {
        dirty = true;
        main.removeCallbacks(settled);
        if (active) main.postDelayed(settled, 2000);
    }
    private final Runnable settled = () -> { if (active && dirty) refresh(); };
    void stop() {
        main.removeCallbacks(settled);
        dirty |= reading;   // its result is dropped below: read again on the way back
        ShelfReader.prefs(context).edit().putString(ShelfReader.SEEN, turns.save()).apply();
        active = false; generation++; reading = false; refreshAgain = false; forceNext = false; sourcesWanted = false; icons = null; images.pause();
        // Home is out of sight: what it shows stays (the hero's picture, the cards on screen, the band's frost), so
        // its return is instant; other hero pictures, other groups' thumbnails and other washes go.
        heroImages.hide();
        java.util.Set<String> onScreen = new HashSet<>();
        for (int i = 0; i < perRow; i++) {
            int pos = page * perRow + i;
            if (pos < items.size()) onScreen.add(ShelfImages.key(items.get(pos)));
        }
        images.keepOnly(onScreen, bitmap -> hero.showing(bitmap) || onCard(bitmap));
        hero.keepShownWash();
        if (dialog != null) dialog.dismiss();
        if (menu != null) menu.dismiss();
    }
    private boolean onCard(Bitmap bitmap) {
        for (ImageView image : art) {
            android.graphics.drawable.Drawable d = image.getDrawable();
            if (d instanceof android.graphics.drawable.BitmapDrawable && ((android.graphics.drawable.BitmapDrawable) d).getBitmap() == bitmap) return true;
        }
        return false;
    }
    void close() { closed = true; stop(); watch(false); images.close(); heroImages.close(); reader.shutdownNow(); }
    void trim() { images.trim(); heroImages.trim(); hero.trim(); host.wash(null); for (ImageView image : art) { image.setImageDrawable(null); image.setTag(null); } }
    private void refresh() { refresh(false); }
    private void refresh(boolean force) {
        if (!active) return;
        if (reading) { refreshAgain = true; forceNext |= force; return; }
        reading = true; dirty = false; int request = ++generation;
        boolean first = lastRead == 0;
        reader.execute(() -> {
            if (first) {   // a new process: the list as last read, at once, instead of an empty row until this read ends
                ShelfReader.Result known = ShelfReader.lastKnown(context);
                main.post(() -> { if (active && request == generation && lastRead == 0) { data = known; if (!hasFocus()) apply(false); } });
            }
            ShelfReader.Result result = ShelfReader.read(context);
            main.post(() -> {
                if (!active || request != generation) return;
                reading = false; lastRead = SystemClock.elapsedRealtime();
                data = result;
                // A user already navigating keeps the current selection snapshot.
                if (force || !hasFocus()) apply(false); else pickAgain = true;
                if (sourcesWanted) sources();
                if (refreshAgain) { boolean next = forceNext; refreshAgain = false; forceNext = false; refresh(next); }
            });
        });
    }
    /** Picks the row's list again; preserve: the owner changed it from a card, so focus stays on that item. */
    private void apply(boolean preserve) {
        pickAgain = false;
        boolean turn = !preserve && turns.due(SystemClock.elapsedRealtime());
        if (turn) turns.next(SystemClock.elapsedRealtime());
        List<ShelfPicker.Item> before = items;
        int group = page * perRow;
        items = ShelfReader.select(context, data, turns);
        // The next suggestions begin at the first group again.
        index = ShelfPicker.place(items, index < before.size() ? before.get(index).key() : "", turn ? index % perRow : index, perRow, preserve);
        page = index / perRow;
        // Other cards under the owner's eyes fade in instead of jumping; the usual refresh changes none of them.
        if (animate && active && !preserve && !before.isEmpty() && !ShelfPicker.same(before, items, group, group + perRow)) {
            strip.setAlpha(0f);
            strip.animate().alpha(1f).setDuration(260).start();
        }
        bind(); place();
        if (preserve || strip.hasFocus()) focus(index);
    }
    private void bind() {
        boolean none = items.isEmpty();
        empty.setVisibility(none && lastRead > 0 ? VISIBLE : GONE);   // not before a first read has said so
        strip.setVisibility(none ? INVISIBLE : VISIBLE);
        int groups = (items.size() + perRow - 1) / perRow;
        while (dots.getChildCount() < groups) dots.addView(dot(), dotParams());
        for (int i = 0; i < dots.getChildCount(); i++) {
            View dot = dots.getChildAt(i);
            dot.setVisibility(groups > 1 && i < groups ? VISIBLE : GONE);
            dot.setActivated(i == page);
        }
        for (int i = 0; i < perRow; i++) {
            int pos = page * perRow + i;
            // A short last group keeps its slots: the cards there do not stretch.
            cards[i].setVisibility(pos < items.size() ? VISIBLE : INVISIBLE);
            if (pos >= items.size()) { art[i].setImageDrawable(null); art[i].setTag(null); continue; }
            ShelfPicker.Item item = items.get(pos);
            cards[i].setContentDescription(item.title + ", " + name(item.owner) + ", " + item.reason);
            art[i].setScaleType(item.square ? ImageView.ScaleType.FIT_CENTER : ImageView.ScaleType.CENTER_CROP);
            // The dark card only shows round square art; under a cropped picture it was a hidden full-card fill.
            cards[i].setBackgroundColor(item.square ? 0xFF17191E : 0);
            // The app's banner only stands in until the thumbnail is there; with it cached, load() shows it at once.
            if (images.cached(item) == null) {
                android.graphics.drawable.Drawable banner = banner(item.owner);
                if (banner != null) art[i].setImageDrawable(banner); else art[i].setImageResource(R.drawable.ic_np_music);
            }
            if (active) { images.load(item, art[i]); turns.shown(item); }
        }
        showHero();
    }
    boolean focusFromDock(int column) {
        if (!engaged()) return false;
        if (items.isEmpty()) { sources.requestFocus(); return true; }
        focus(Math.min(items.size() - 1, page * perRow + HomeGeometry.cardAboveDock(column, perRow, columns))); return true;
    }
    void focusSources() { sources.requestFocus(); }
    void focus(int to) {
        if (items.isEmpty()) { sources.requestFocus(); return; }
        index = Math.max(0, Math.min(to, items.size() - 1));
        if (page != index / perRow) { page = index / perRow; bind(); }
        cards[index % perRow].requestFocus();
    }
    /** App labels and banners, read once per app: each read went through PackageManager and the app's resources. */
    private final Map<String, String> names = new HashMap<>();
    private final Map<String, android.graphics.drawable.Drawable> banners = new HashMap<>();

    private String name(String owner) {
        String name = names.get(owner);
        if (name == null) { name = ShelfReader.appName(context, owner); names.put(owner, name); }
        return name;
    }

    private android.graphics.drawable.Drawable banner(String owner) {
        if (banners.containsKey(owner)) return banners.get(owner);
        android.graphics.drawable.Drawable banner;
        try { banner = context.getPackageManager().getApplicationBanner(owner); }
        catch (android.content.pm.PackageManager.NameNotFoundException gone) { banner = null; }
        banners.put(owner, banner);
        return banner;
    }

    /** The hero stands for the current suggestion whether the row or the dock has focus. */
    private void showHero() {
        if (!engaged() || items.isEmpty()) { showPhoto(); return; }
        ShelfPicker.Item item = items.get(Math.min(index, items.size() - 1));
        hero.show(item, name(item.owner));
        if (!heroArt) { hero.showArt(item.key(), null, false); host.wash(null); return; }   // Soft colour or Plain
        Bitmap sharp = heroImages.sharp(item);
        if (sharp != null) {
            hero.showArt(item.key(), sharp, !item.square);   // seen a moment ago: straight to the sharp picture
        } else {
            // Only a first visit shows the card's small picture while the sharp one downloads; one already on disk
            // decodes in a moment, so the previous picture stays until it is ready instead of flashing the small one.
            if (!heroImages.onDisk(item)) hero.showArt(item.key(), images.cached(item), false);
            heroImages.request(item, (shown, art) -> {
                hero.showArt(shown.key(), art != null ? art : images.cached(shown), art != null && !shown.square);
                host.wash(lowered ? null : hero.wash());   // the band's frost follows the picture
            });
        }
        host.wash(lowered ? null : hero.wash());
    }
    private void setAwake(boolean value) {
        if (awake == value) return;
        awake = value;
        float scale = value ? wakeScale : restScale, headingScale = HomeGeometry.headingScale(value, scale);
        // A row woken so tall it reaches the title hides the title (the title's box ends about 150dp down).
        float top = HomeGeometry.rowBottom(columns, rowsBelowDock) - HomeGeometry.rowHeight(perRow) * scale;
        hero.setTitleRoom(!value || top >= 150f);
        // The heading is a layer while it moves and while the row is awake: shadowed text drawn at a changing scale
        // re-rasterised its glyphs every frame and, at each new blur radius, compiled a shader (60-80 ms a time on
        // this GPU, the first time the row woke). The layer is rasterised once at the text's own size, so it is exact
        // at 1.0 (awake) and is drawn scaled on the way; at rest the text is drawn as text again.
        header.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        if (!animate) {
            setScaleX(scale); setScaleY(scale); header.setScaleX(headingScale); header.setScaleY(headingScale);
            if (!value) header.setLayerType(View.LAYER_TYPE_NONE, null);
            return;
        }
        // No offscreen layer for the row: the cards' pictures scale as they are drawn, cheaper than a row-sized texture.
        animate().scaleX(scale).scaleY(scale).setDuration(320).setInterpolator(ROW_CURVE).start();
        header.animate().scaleX(headingScale).scaleY(headingScale).setDuration(320).setInterpolator(ROW_CURVE)
                .withEndAction(() -> { if (!awake) header.setLayerType(View.LAYER_TYPE_NONE, null); }).start();
    }
    private void grow(View v, float scale, int ms) {
        v.animate().cancel();
        if (!animate) { v.setScaleX(scale); v.setScaleY(scale); return; }
        v.animate().scaleX(scale).scaleY(scale).setDuration(ms).setInterpolator(FOCUS_CURVE).start();
    }
    /** OK down: the pressed scale at once; OK up: back to focused. A long-OK menu takes focus, which resets it. */
    private void press(View v, KeyEvent event, float pressed, float focused) {
        if (event.getRepeatCount() != 0 || !v.isFocused() || !animate) return;
        boolean down = event.getAction() == KeyEvent.ACTION_DOWN;
        v.animate().cancel();
        v.animate().scaleX(down ? pressed : focused).scaleY(down ? pressed : focused).setDuration(down ? 80 : 200)
                .setInterpolator(down ? new DecelerateInterpolator() : FOCUS_CURVE).start();
    }
    private static boolean isSelect(int code) {
        return code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER || code == KeyEvent.KEYCODE_NUMPAD_ENTER;
    }
    private void open(int pos) {
        if (pos >= items.size()) return; ShelfPicker.Item item = items.get(pos);
        android.content.Intent intent = ShelfReader.target(context, item);
        try {
            if (intent == null) throw new IllegalStateException(); context.startActivity(intent);
            List<ShelfPicker.Item> recent = new ArrayList<>(); recent.add(item.reason("Recently opened"));
            for (ShelfPicker.Item previous : ShelfReader.load(context, "recent"))
                if (!previous.key().equals(item.key()) && recent.size() < 6) recent.add(previous);
            ShelfReader.save(context, "recent", recent); pickAgain = true;
        } catch (RuntimeException gone) { Toast.makeText(context, "This item is no longer available", Toast.LENGTH_SHORT).show(); }
    }
    /** Hold OK (or Menu) on a card: Pin or Unpin, and Hide, in the glass menu over the card (screen 16). */
    private void itemMenu(int pos) {
        if (pos >= items.size()) return; ShelfPicker.Item item = items.get(pos);
        List<ShelfPicker.Item> pins = ShelfReader.load(context, "pins");
        boolean pinned = false; for (ShelfPicker.Item pin : pins) if (pin.key().equals(item.key())) pinned = true;
        final boolean wasPinned = pinned;
        GlassMenu m = new GlassMenu(context, item.title, !animate);
        m.add(context.getString(pinned ? R.string.menu_unpin : R.string.menu_pin), () -> {
            if (wasPinned) pins.removeIf(pin -> pin.key().equals(item.key()));
            else if (pins.size() < 2) pins.add(item);
            else { Toast.makeText(context, "Two pins maximum. Unpin an item first.", Toast.LENGTH_SHORT).show(); return; }
            ShelfReader.save(context, "pins", pins);
            main.post(() -> apply(true));
        });
        m.add(context.getString(R.string.menu_hide), () -> {
            Set<String> hidden = new HashSet<>(ShelfReader.prefs(context).getStringSet("hidden", new HashSet<>()));
            // Full: what its app no longer shares cannot come back, so it need not be remembered.
            if (hidden.size() >= 64) {
                Set<String> shared = new HashSet<>();
                for (ShelfPicker.Item known : data.items) shared.add(known.key());
                hidden.retainAll(shared);
            }
            if (hidden.size() >= 64) {
                Toast.makeText(context, "Hidden list full. Restore hidden suggestions in Apps in For you first.", Toast.LENGTH_SHORT).show(); return;
            }
            hidden.add(item.key());
            ShelfReader.prefs(context).edit().putStringSet("hidden", hidden).apply();
            main.post(() -> apply(true));
        });
        menu = m;
        m.setOnDismissListener(() -> { if (menu != m) return; menu = null; if (active) focus(index); });
        m.show(cards[pos % perRow], (View) getParent());
    }
    void setWallpaper(String value) { style = value; heroArt = HomeChoices.ART.equals(value); }
    /** Opens Apps in For you (from Launcher settings). */
    void sources() { if (engaged()) showSources(); }
    private void showSources() {
        sourcesWanted = lastRead == 0 || icons == null;
        if (sourcesWanted) { loadIcons(); return; }
        ShelfSourcesDialog settings = new ShelfSourcesDialog(context, data, icons, !animate,
                () -> apply(false), () -> { dirty = true; refresh(true); }, () -> {
                    ShelfReader.prefs(context).edit().putBoolean(ShelfReader.ENABLED, false).apply();
                    host.dock(); editing(false); stop();
                });
        show(settings.dialog(), () -> sources.requestFocus());
    }
    private void show(Dialog value, Runnable restore) {
        dialog = value; value.setOnDismissListener(d -> { if (dialog == value) dialog = null; if (active) restore.run(); }); value.show();
    }
    private void loadIcons() {
        if (icons != null || iconsLoading || lastRead == 0) return;
        iconsLoading = true;
        List<String> owners = data.sources;
        new Thread(() -> {
            Map<String, android.graphics.drawable.Drawable> loaded = new HashMap<>();
            for (String owner : owners) loaded.put(owner, ShelfSourcesDialog.icon(context, owner));
            main.post(() -> {
                iconsLoading = false;
                if (!active) return;
                icons = loaded;
                if (sourcesWanted) sources();
            });
        }, "app-icons").start();
    }
    /** At rest a circle around the icon (4 + 14 + 4dp); with focus the icon and its name. */
    private void nameSources(boolean named) {
        sources.setText(named ? context.getString(R.string.sources_button) : "");
        sources.setCompoundDrawablePadding(named ? dp(5) : 0);
        sources.setPadding(dp(named ? 9 : 4), 0, dp(named ? 11 : 4), 0);
    }
    private StateListDrawable pillBackground() {
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_focused}, rounded(0xFFFFFFFF, dp(11)));
        states.addState(new int[]{}, rounded(0x2BFFFFFF, dp(11)));
        return states;
    }
    private static ColorStateList pillText() {
        return new ColorStateList(new int[][]{{android.R.attr.state_focused}, {}}, new int[]{0xFF0D0E12, 0xFFFFFFFF});
    }
    private View dot() {
        View dot = new View(context);
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_activated}, rounded(0xFFFFFFFF, dp(2.5f)));
        states.addState(new int[]{}, rounded(0x66FFFFFF, dp(2.5f)));
        dot.setBackground(states);
        return dot;
    }
    private LayoutParams dotParams() {
        LayoutParams p = new LayoutParams(Math.round(dp(5)), Math.round(dp(5))); p.rightMargin = Math.round(dp(4.5f)); return p;
    }
    private static GradientDrawable rounded(int color, float radius) {
        GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(radius); return d;
    }
    private TextView label(String text, float size, int color, int font) {
        TextView v = new TextView(context); v.setText(text); v.setTextSize(TypedValue.COMPLEX_UNIT_SP, size); v.setTextColor(color);
        v.setTypeface(UiFont.get(context, font)); v.setSingleLine(true); v.setIncludeFontPadding(false);
        v.setGravity(Gravity.CENTER_VERTICAL); return v;
    }
    private int dp(float n) { return Math.round(n * getResources().getDisplayMetrics().density); }
}
