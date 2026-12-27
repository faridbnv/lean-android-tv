package com.gathin.tvhome;

import android.content.Context;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The control panel opened from the dock: the player tile, a Launcher settings tile and the Inputs, Wi-Fi and
 * TV settings pills, on glass at the top right (concept B). It is a plain overlay in the root frame; the arrow
 * keys follow PanelFocus. Opening and closing never touch the grid, so the dock stays where it is.
 */
final class ControlPanel extends LinearLayout {
    interface Host {
        void close();
        void inputs(View anchor);
        void wifi();
        void tvSettings();
        void launcherSettings();
        void launcherMenu(View anchor);
    }

    private static final float FOCUS_SCALE = 1.07f, PRESSED_SCALE = 1.02f;
    private static final Interpolator FOCUS_CURVE = new PathInterpolator(.2f, .9f, .25f, 1.12f);

    private final Host host;
    private final NowPlayingPanel player;
    private final LinearLayout lower;
    private final TextView launcher, inputs, wifi, tvSettings;
    private final View[] places = new View[8];
    private boolean inputsAvailable = true;

    ControlPanel(Context context, FrameLayout root, Host host) {
        super(context);
        this.host = host;
        setOrientation(VERTICAL);
        setVisibility(GONE);
        // A focused tile or pill grows to 1.07 past its row; nothing on the way up may cut its rounded ends.
        setClipChildren(false);
        setClipToPadding(false);
        player = new NowPlayingPanel(context);
        addView(player, new LayoutParams(-1, -2));
        lower = new LinearLayout(context);
        lower.setClipChildren(false);
        launcher = tile(R.string.launcher_settings, 26, true);
        launcher.setGravity(Gravity.CENTER);
        launcher.setPadding(dp(8), dp(8), dp(8), dp(8));
        launcher.setCompoundDrawablePadding(dp(8));
        launcher.setCompoundDrawablesRelative(null, icon(R.drawable.ic_panel_launcher, 40), null, null);
        launcher.setCompoundDrawableTintList(NowPlayingPanel.controlTint(context));
        launcher.setOnLongClickListener(v -> { host.launcherMenu(v); return true; });
        lower.addView(launcher, new LayoutParams(dp(100), dp(136)));
        LinearLayout pills = new LinearLayout(context);
        pills.setOrientation(VERTICAL);
        pills.setClipChildren(false);
        inputs = pill(R.string.inputs, R.drawable.ic_input);
        wifi = pill(R.string.wifi, R.drawable.ic_wifi);
        tvSettings = pill(R.string.panel_tv_settings, R.drawable.ic_settings);
        pills.addView(inputs, pillParams(false));
        pills.addView(wifi, pillParams(true));
        pills.addView(tvSettings, pillParams(true));
        LayoutParams pp = new LayoutParams(dp(127), -2);
        pp.leftMargin = dp(8);
        lower.addView(pills, pp);
        addView(lower, new LayoutParams(-2, -2));

        places[PanelFocus.BACK] = player.control(PanelFocus.BACK);
        places[PanelFocus.TOGGLE] = player.control(PanelFocus.TOGGLE);
        places[PanelFocus.FORWARD] = player.control(PanelFocus.FORWARD);
        places[PanelFocus.OPEN] = player.control(PanelFocus.OPEN);
        places[PanelFocus.LAUNCHER] = launcher;
        places[PanelFocus.INPUTS] = inputs;
        places[PanelFocus.WIFI] = wifi;
        places[PanelFocus.TV_SETTINGS] = tvSettings;
        for (int place = 0; place < places.length; place++) attach(places[place], place);
        launcher.setOnClickListener(v -> host.launcherSettings());
        inputs.setOnClickListener(v -> host.inputs(inputs));
        wifi.setOnClickListener(v -> host.wifi());
        tvSettings.setOnClickListener(v -> host.tvSettings());

        // The root clips the panel to its own bounds, so the 1.07 focus growth needs room inside it: 6dp of padding,
        // taken back from the margins so the tiles stay exactly at the design's 64dp top and 46dp right.
        int grow = dp(6);
        setPadding(grow, grow, grow, grow);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(235) + 2 * grow, -2, Gravity.TOP | Gravity.RIGHT);
        lp.topMargin = dp(64) - grow;
        lp.rightMargin = dp(46) - grow;
        root.addView(this, lp);
    }

    NowPlayingPanel player() { return player; }
    View inputsPill() { return inputs; }
    boolean isOpen() { return getVisibility() == VISIBLE; }

    /** The Inputs pill is shown only where the TV has something to list. */
    void setInputsAvailable(boolean available) {
        inputsAvailable = available;
        inputs.setVisibility(available ? VISIBLE : GONE);
    }

    void open() {
        refreshLayout();
        setAlpha(0f);
        setVisibility(VISIBLE);
        animate().alpha(1f).setDuration(160).start();
        focus(PanelFocus.initial(available()));
    }

    void close() {
        animate().cancel();
        setVisibility(GONE);
    }

    /**
     * The player started, ended or lost a control. If the focused control's place vanishes (playback ended, the
     * session dropped a button), focus moves to the play button, or to Inputs once there is no player, instead of
     * wherever Android's focus search would land when the view goes away.
     */
    void bindPlayer(NowPlaying.Track value) {
        View had = isOpen() && player.hasFocus() ? findFocus() : null;
        player.bind(value);
        refreshLayout();
        if (had != null && !(had.isShown() && had.isEnabled() && had.isFocusable())) {
            focus(value == null ? PanelFocus.firstPill(available()) : PanelFocus.initial(available()));
        }
    }

    private void refreshLayout() {
        LayoutParams lp = (LayoutParams) lower.getLayoutParams();
        lp.topMargin = player.showing() ? dp(8) : 0;
        lower.setLayoutParams(lp);
    }

    private int available() {
        int mask = 0;
        for (int place = 0; place < places.length; place++) {
            View view = places[place];
            if (view.isShown() && view.isEnabled() && view.isFocusable()) mask |= PanelFocus.bit(place);
        }
        if (!inputsAvailable) mask &= ~PanelFocus.bit(PanelFocus.INPUTS);
        return mask;
    }

    private void focus(int place) {
        if (place >= 0 && place < places.length) places[place].requestFocus();
    }

    private void attach(View view, int place) {
        view.setFocusable(true);
        view.setClickable(true);
        view.setOnFocusChangeListener((v, focused) -> scale(v, focused ? FOCUS_SCALE : 1f, 200, FOCUS_CURVE));
        view.setOnKeyListener((v, code, event) -> {
            if (code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER || code == KeyEvent.KEYCODE_NUMPAD_ENTER) {
                // Pressed look at once on OK down, back to focused on release; the view's own pressed state draws the grey.
                if (event.getRepeatCount() == 0 && v.isFocused()) {
                    boolean down = event.getAction() == KeyEvent.ACTION_DOWN;
                    scale(v, down ? PRESSED_SCALE : FOCUS_SCALE, down ? 80 : 120, down ? new DecelerateInterpolator() : FOCUS_CURVE);
                }
                return false;
            }
            int direction;
            switch (code) {
                case KeyEvent.KEYCODE_DPAD_UP: direction = PanelFocus.UP; break;
                case KeyEvent.KEYCODE_DPAD_DOWN: direction = PanelFocus.DOWN; break;
                case KeyEvent.KEYCODE_DPAD_LEFT: direction = PanelFocus.LEFT; break;
                case KeyEvent.KEYCODE_DPAD_RIGHT: direction = PanelFocus.RIGHT; break;
                default: return false;
            }
            if (event.getAction() != KeyEvent.ACTION_DOWN) return true;
            int to = PanelFocus.next(place, direction, available());
            if (to == PanelFocus.CLOSE) host.close();
            else focus(to);
            return true;
        });
    }

    private static void scale(View view, float scale, int ms, Interpolator curve) {
        view.animate().cancel();
        view.animate().scaleX(scale).scaleY(scale).setDuration(ms).setInterpolator(curve).start();
    }

    private TextView tile(int label, int radiusDp, boolean glassAtRest) {
        TextView view = new TextView(getContext());
        view.setText(label);
        view.setTextSize(13.5f);
        view.setTypeface(UiFont.get(getContext(), R.string.font_medium));
        view.setTextColor(NowPlayingPanel.controlTint(getContext()));
        view.setBackground(NowPlayingPanel.surface(getContext(), radiusDp, glassAtRest));
        return view;
    }

    private TextView pill(int label, int iconRes) {
        // Glass at rest like the tiles: the design's 17% white washed out over bright hero art on the TV.
        TextView view = tile(label, 20, true);
        view.setGravity(Gravity.CENTER_VERTICAL);
        view.setPadding(dp(14), 0, dp(10), 0);
        view.setCompoundDrawablePadding(dp(9));
        view.setCompoundDrawablesRelative(icon(iconRes, 18), null, null, null);
        view.setCompoundDrawableTintList(NowPlayingPanel.controlTint(getContext()));
        view.setSingleLine(true);
        return view;
    }

    private LayoutParams pillParams(boolean gap) {
        LayoutParams lp = new LayoutParams(-1, dp(40));
        if (gap) lp.topMargin = dp(8);
        return lp;
    }

    private android.graphics.drawable.Drawable icon(int res, int sizeDp) {
        android.graphics.drawable.Drawable d = getContext().getDrawable(res).mutate();
        d.setBounds(0, 0, dp(sizeDp), dp(sizeDp));
        return d;
    }

    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }
}
