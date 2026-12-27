package com.gathin.tvhome;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Edit mode as its own place (screens 23 to 26): a warm dark surface instead of the hero, an EDITING tag, the step's
 * title and instructions in amber, and a focusable Done above the dock. Nothing else on Home moves for it; the capsule
 * steps aside while it shows. Ordinary focus stays white elsewhere; here everything is amber.
 */
final class EditStage {
    interface Host { void done(); void backToPlace(); }

    static final int AMBER = 0xFFFFC24D, AMBER_PRESSED = 0xFFE0A93F, AMBER_DEEP = 0xFF2A2010, HINT = 0xFFF2E6CD;
    private final View surface;
    private final FrameLayout header;
    private final TextView title, hint, done;
    private final Capsule capsule;
    private final float density;

    /** @param content the root child that holds the grid: the surface goes directly under it, over hero and sky. */
    EditStage(Context context, FrameLayout root, View content, Capsule capsule, boolean reducedMotion, Host host) {
        this.capsule = capsule;
        density = context.getResources().getDisplayMetrics().density;
        surface = new View(context);
        surface.setBackgroundColor(0xFF15110A);
        surface.setVisibility(View.GONE);
        surface.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        root.addView(surface, root.indexOfChild(content), new FrameLayout.LayoutParams(-1, -1));

        header = new FrameLayout(context);
        header.setVisibility(View.GONE);
        header.setClipChildren(false);
        LinearLayout words = new LinearLayout(context);
        words.setOrientation(LinearLayout.VERTICAL);
        TextView tag = text(context, 12, AMBER_DEEP);
        tag.setText(R.string.edit_tag);
        tag.setAllCaps(true);
        tag.setTypeface(UiFont.get(context, R.string.font_bold));
        tag.setLetterSpacing(0.08f);
        tag.setPadding(dp(6), dp(3), dp(6), dp(3));
        GradientDrawable tagFill = new GradientDrawable();
        tagFill.setColor(AMBER);
        tagFill.setCornerRadius(dp(5));
        tag.setBackground(tagFill);
        words.addView(tag, new LinearLayout.LayoutParams(-2, -2));
        title = text(context, 26, AMBER);
        title.setTypeface(UiFont.get(context, R.string.font_bold));
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-2, -2);
        tp.topMargin = dp(8);
        words.addView(title, tp);
        hint = text(context, 15, HINT);
        hint.setTypeface(UiFont.get(context, R.string.font_regular));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-2, -2);
        hp.topMargin = dp(8);
        words.addView(hint, hp);
        FrameLayout.LayoutParams wp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.LEFT);
        wp.leftMargin = dp(46);
        wp.topMargin = dp(18);
        header.addView(words, wp);

        done = text(context, 16, AMBER);
        done.setTypeface(UiFont.get(context, R.string.font_bold));
        done.setText(R.string.edit_done);
        done.setGravity(Gravity.CENTER);
        done.setFocusable(true);
        done.setClickable(true);
        done.setBackground(doneBackground());
        done.setTextColor(new ColorStateList(new int[][]{{android.R.attr.state_pressed}, {android.R.attr.state_focused}, {}},
                new int[]{AMBER_DEEP, AMBER_DEEP, AMBER}));
        done.setOnClickListener(v -> host.done());
        done.setOnFocusChangeListener((v, focused) -> scale(v, focused ? 1.08f : 1f, reducedMotion));
        done.setOnKeyListener((v, code, event) -> {
            if (event.getAction() != KeyEvent.ACTION_DOWN) {
                if (code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER) scale(v, 1.08f, true);
                return false;
            }
            switch (code) {
                case KeyEvent.KEYCODE_DPAD_DOWN: host.backToPlace(); return true;
                case KeyEvent.KEYCODE_DPAD_UP: case KeyEvent.KEYCODE_DPAD_LEFT: case KeyEvent.KEYCODE_DPAD_RIGHT: return true;
                case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: scale(v, 1.02f, true); return false;
                default: return false;
            }
        });
        FrameLayout.LayoutParams dp = new FrameLayout.LayoutParams(dp(95), dp(38), Gravity.TOP | Gravity.RIGHT);
        dp.rightMargin = dp(46);
        dp.topMargin = dp(31);
        header.addView(done, dp);
        root.addView(header, new FrameLayout.LayoutParams(-1, dp(130), Gravity.TOP));
    }

    void show(String step, String help) {
        title.setText(step);
        hint.setText(help);
        if (header.getVisibility() == View.VISIBLE) return;
        capsule.setEditing(true);
        surface.setVisibility(View.VISIBLE);
        header.setVisibility(View.VISIBLE);
        header.bringToFront();
    }

    void hide() {
        if (header.getVisibility() != View.VISIBLE) return;
        capsule.setEditing(false);
        surface.setVisibility(View.GONE);
        header.setVisibility(View.GONE);
    }

    void focusDone() { done.requestFocus(); }

    boolean doneFocused() { return done.isFocused(); }

    private StateListDrawable doneBackground() {
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_pressed}, pill(AMBER_PRESSED, 0));
        states.addState(new int[]{android.R.attr.state_focused}, pill(AMBER, 0));
        states.addState(new int[]{}, pill(0, AMBER));
        return states;
    }

    private GradientDrawable pill(int fill, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(19));
        if (stroke != 0) d.setStroke(dp(1.5f), stroke);
        return d;
    }

    private static void scale(View v, float s, boolean at) {
        v.animate().cancel();
        if (at) { v.setScaleX(s); v.setScaleY(s); }
        else v.animate().scaleX(s).scaleY(s).setDuration(160).start();
    }

    private TextView text(Context c, float size, int color) {
        TextView v = new TextView(c);
        v.setTextSize(size);
        v.setTextColor(color);
        v.setTypeface(UiFont.get(c, R.string.font_medium));
        v.setSingleLine(true);
        v.setEllipsize(TextUtils.TruncateAt.END);
        v.setIncludeFontPadding(false);
        return v;
    }

    private int dp(float value) { return Math.round(value * density); }
}
