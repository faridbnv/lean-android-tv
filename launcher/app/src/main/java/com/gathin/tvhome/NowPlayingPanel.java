package com.gathin.tvhome;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * The control panel's player tile: cover, title, artist and the controls the session offers. Which control
 * gets focus, and where the arrows go, is the panel's business (PanelFocus); the playback rules are
 * NowPlaying's and NowPlayingPolicy's, unchanged. Focus navigation originally adapted from samipuro/tv-launcher (MIT).
 */
final class NowPlayingPanel extends LinearLayout {
    private final ImageView cover;
    private final TextView title, artist;
    private final ImageButton previous, toggle, next;
    private final Button open;
    private NowPlaying.Track track;
    private Bitmap artwork;
    private String coverKey;
    private String appPackage;
    private final ShelfImages images;

    NowPlayingPanel(Context context) {
        super(context);
        images = new ShelfImages(context, new android.os.Handler(android.os.Looper.getMainLooper()), true);
        setOrientation(VERTICAL);
        setClipChildren(false);   // the focused transport control grows past its row
        setPadding(dp(12), dp(12), dp(12), dp(10));
        setBackground(glass(22));
        setVisibility(GONE);
        LinearLayout top = new LinearLayout(context);
        cover = new ImageView(context); cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        cover.setBackground(round(0x33000000, 9)); cover.setClipToOutline(true);
        top.addView(cover, new LayoutParams(dp(68), dp(68)));
        LinearLayout words = new LinearLayout(context); words.setOrientation(VERTICAL);
        words.setPadding(dp(10), 0, 0, 0);
        title = label(13.5f, R.string.font_semibold, 0xFFFFFFFF); title.setSingleLine(false); title.setMaxLines(3);
        artist = label(12, R.string.font_regular, context.getColor(R.color.text_secondary));
        words.addView(title); words.addView(artist);
        top.addView(words, new LayoutParams(0, -2, 1));
        addView(top);
        LinearLayout controls = new LinearLayout(context); controls.setGravity(Gravity.CENTER_VERTICAL); controls.setClipChildren(false);
        previous = button(R.drawable.ic_np_previous, R.string.np_previous, -1);
        toggle = button(R.drawable.ic_np_play, R.string.np_play, 0);
        next = button(R.drawable.ic_np_next, R.string.np_next, 1);
        controls.addView(previous); controls.addView(toggle); controls.addView(next);
        controls.addView(new View(context), new LayoutParams(0, 1, 1));
        open = new Button(context); open.setId(View.generateViewId());
        open.setAllCaps(false); open.setTextSize(13.5f); open.setTypeface(UiFont.get(context, R.string.font_medium));
        open.setText(R.string.panel_open); open.setTextColor(controlTint(context)); open.setBackground(pill(15));
        open.setPadding(dp(14), 0, dp(14), 0); open.setMinWidth(0); open.setMinimumWidth(0); open.setMinHeight(0); open.setMinimumHeight(0);
        open.setOnClickListener(v -> { if (!NowPlaying.open(context, track)) unavailable(); });
        controls.addView(open, new LayoutParams(-2, dp(30)));
        LayoutParams cp = new LayoutParams(-1, -2); cp.topMargin = dp(10);
        addView(controls, cp);
    }

    /** The control for a PanelFocus place (BACK, TOGGLE, FORWARD or OPEN). */
    View control(int place) {
        switch (place) {
            case PanelFocus.BACK: return previous;
            case PanelFocus.TOGGLE: return toggle;
            case PanelFocus.FORWARD: return next;
            default: return open;
        }
    }

    ShelfImages images() { return images; }
    boolean showing() { return getVisibility() == VISIBLE && track != null; }

    void bind(NowPlaying.Track value) {
        track = value;
        if (value == null) {
            images.pause(); cover.setTag(null); coverKey = null;
            cover.setImageDrawable(null); artwork = null; title.setText(""); artist.setText("");
            setVisibility(GONE); return;
        }
        text(title, value.title); text(artist, value.artist);
        artist.setVisibility(value.artist.isEmpty() ? GONE : VISIBLE);
        String pkg = value.controller.getPackageName();
        if (!pkg.equals(appPackage)) {
            appPackage = pkg; String app = pkg;
            try { app = getContext().getPackageManager().getApplicationLabel(
                    getContext().getPackageManager().getApplicationInfo(app, 0)).toString(); }
            catch (android.content.pm.PackageManager.NameNotFoundException ignored) { }
            open.setContentDescription(getContext().getString(R.string.np_open) + ": " + app);
        }
        if (value.art != null) {
            cover.setTag(null); coverKey = null;
            if (artwork != value.art) cover.setImageBitmap(value.art);
        } else {
            String key = value.controller.getPackageName() + "\n" + value.artUri;
            if (artwork != null || !key.equals(coverKey)) cover.setImageResource(R.drawable.ic_np_music);
            coverKey = key;
            if (!value.artUri.isEmpty()) images.load(value.controller.getPackageName(), value.artUri, cover);
            else cover.setTag(null);
        }
        artwork = value.art;
        toggle.setImageResource(value.playing ? R.drawable.ic_np_pause : R.drawable.ic_np_play);
        toggle.setContentDescription(getContext().getString(value.playing ? R.string.np_pause : R.string.np_play));
        int backAction = NowPlayingPolicy.sideAction(value.actions, false), forwardAction = NowPlayingPolicy.sideAction(value.actions, true);
        previous.setImageResource(backAction == 2 ? R.drawable.ic_np_rewind : R.drawable.ic_np_previous);
        next.setImageResource(forwardAction == 2 ? R.drawable.ic_np_forward : R.drawable.ic_np_next);
        previous.setContentDescription(getContext().getString(backAction == 2 ? R.string.np_back : R.string.np_previous));
        next.setContentDescription(getContext().getString(forwardAction == 2 ? R.string.np_forward : R.string.np_next));
        setAvailable(previous, backAction != 0);
        setAvailable(toggle, NowPlayingPolicy.canToggle(value.playing, value.actions));
        setAvailable(next, forwardAction != 0);
        setVisibility(VISIBLE);
    }

    void close() { cover.setTag(null); images.close(); }

    /**
     * Home stopped: only the playing track's cover stays in memory (the capsule shows the same one, read from here),
     * so it is there at once on the way back; earlier tracks' covers come back from the disk cache.
     */
    void keepShownCover() {
        images.keepOnly(coverKey == null ? java.util.Collections.emptySet() : java.util.Collections.singleton(coverKey), null);
    }

    /** The older flat focus look, still used by the For you row, the edit header and the Sources list. */
    static android.graphics.drawable.Drawable focusBackground() {
        StateListDrawable states = new StateListDrawable();
        GradientDrawable focused = new GradientDrawable(); focused.setColor(0xFFFFFFFF); focused.setCornerRadius(40);
        states.addState(new int[] {android.R.attr.state_focused}, focused);
        states.addState(new int[] {}, new android.graphics.drawable.ColorDrawable(0x00000000)); return states;
    }
    static ColorStateList controlTint() {
        return new ColorStateList(new int[][] {{android.R.attr.state_focused}, {}}, new int[] {0xFF111111, 0xFFFFFFFF});
    }

    /**
     * A panel surface: white while focused, the pressed grey while OK is down, and at rest either the lighter
     * control tint (pills, transport) or the panel glass with its rim (the launcher tile).
     */
    static android.graphics.drawable.Drawable surface(Context context, int radiusDp, boolean glassAtRest) {
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[] {android.R.attr.state_pressed}, round(context.getColor(R.color.pressed_fill), radiusDp, context));
        states.addState(new int[] {android.R.attr.state_focused}, round(0xFFFFFFFF, radiusDp, context));
        states.addState(new int[] {}, glassAtRest ? glass(context, radiusDp) : round(context.getColor(R.color.control_rest), radiusDp, context));
        return states;
    }
    static ColorStateList controlTint(Context context) {
        int ink = context.getColor(R.color.ink_on_focus);
        return new ColorStateList(new int[][] {{android.R.attr.state_pressed}, {android.R.attr.state_focused}, {}}, new int[] {ink, ink, 0xFFFFFFFF});
    }
    static android.graphics.drawable.Drawable glass(Context context, int radiusDp) {
        GradientDrawable d = round(context.getColor(R.color.glass_panel), radiusDp, context);
        d.setStroke(Math.max(1, Math.round(0.75f * context.getResources().getDisplayMetrics().density)), context.getColor(R.color.glass_rim));
        return d;
    }
    private static GradientDrawable round(int color, int radiusDp, Context context) {
        GradientDrawable d = new GradientDrawable(); d.setColor(color);
        d.setCornerRadius(radiusDp * context.getResources().getDisplayMetrics().density); return d;
    }
    private android.graphics.drawable.Drawable pill(int radiusDp) { return surface(getContext(), radiusDp, false); }
    private android.graphics.drawable.Drawable glass(int radiusDp) { return glass(getContext(), radiusDp); }
    private GradientDrawable round(int color, int radiusDp) { return round(color, radiusDp, getContext()); }

    private void setAvailable(View button, boolean available) {
        button.setEnabled(available); button.setFocusable(available); button.setAlpha(available ? 1f : 0.25f);
    }
    private static void text(TextView view, String value) {
        if (!TextUtils.equals(view.getText(), value)) view.setText(value);
    }
    private ImageButton button(int icon, int description, int command) {
        ImageButton button = new ImageButton(getContext()); button.setId(View.generateViewId()); button.setImageResource(icon);
        button.setScaleType(ImageView.ScaleType.CENTER_INSIDE); button.setPadding(dp(7), dp(7), dp(7), dp(7));
        button.setImageTintList(controlTint(getContext())); button.setBackground(pill(17));
        button.setContentDescription(getContext().getString(description));
        button.setOnClickListener(v -> { if (!NowPlaying.control(track, command)) unavailable(); });
        LayoutParams lp = new LayoutParams(dp(34), dp(34)); lp.rightMargin = dp(6); button.setLayoutParams(lp); return button;
    }
    private TextView label(float size, int font, int color) {
        TextView view = new TextView(getContext()); view.setTextSize(size); view.setTextColor(color); view.setSingleLine(true);
        view.setEllipsize(TextUtils.TruncateAt.END); view.setIncludeFontPadding(false);
        view.setTypeface(UiFont.get(getContext(), font)); return view;
    }
    private void unavailable() { Toast.makeText(getContext(), R.string.np_unavailable, Toast.LENGTH_SHORT).show(); }
    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }
}
