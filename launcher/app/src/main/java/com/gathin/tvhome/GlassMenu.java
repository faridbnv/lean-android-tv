package com.gathin.tvhome;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * The long-OK menu (screens 15 and 16): a 260dp glass card over the item it is for, a quiet title line and a few
 * rows. Up and Down stop at the ends, Left and Right stay, Back closes it and focus goes back to the item.
 */
final class GlassMenu {
    private static final float FOCUS_SCALE = 1.03f;

    private final Context context;
    private final float density;
    private final boolean reducedMotion;
    private final LinearLayout card;
    private final PopupWindow popup;
    private final List<View> rows = new ArrayList<>();

    GlassMenu(Context context, String title, boolean reducedMotion) {
        this.context = context;
        this.reducedMotion = reducedMotion;
        density = context.getResources().getDisplayMetrics().density;
        card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setClipChildren(false);
        card.setClipToPadding(false);
        int pad = dp(7);
        card.setPadding(pad, pad, pad, pad);
        GradientDrawable glass = new GradientDrawable();
        glass.setColor(0xB80E0F14);
        glass.setCornerRadius(dp(17));
        glass.setStroke(Math.max(1, Math.round(0.75f * density)), 0x24FFFFFF);
        card.setBackground(glass);
        if (title != null && !title.isEmpty()) {
            TextView heading = new TextView(context);
            heading.setText(title);
            heading.setTextSize(13);
            heading.setTextColor(0xB3FFFFFF);
            heading.setTypeface(UiFont.get(context, R.string.font_regular));
            heading.setSingleLine(true);
            heading.setEllipsize(TextUtils.TruncateAt.END);
            heading.setPadding(dp(12), dp(6), dp(12), dp(6));
            card.addView(heading);
        }
        popup = new PopupWindow(card, dp(260), ViewGroup.LayoutParams.WRAP_CONTENT, true);
        popup.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));   // needed for Back to dismiss
        popup.setOutsideTouchable(true);
        popup.setAnimationStyle(0);
    }

    PopupWindow popup() { return popup; }

    /** A row that closes the menu, then runs action. */
    GlassMenu add(String label, Runnable action) {
        TextView row = new TextView(context);
        row.setText(label);
        row.setTextSize(15);
        row.setTypeface(UiFont.get(context, R.string.font_medium));
        row.setSingleLine(true);
        row.setEllipsize(TextUtils.TruncateAt.END);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), 0, dp(12), 0);
        row.setFocusable(true);
        row.setClickable(true);
        row.setBackground(rowBackground());
        row.setTextColor(new ColorStateList(new int[][]{{android.R.attr.state_focused}, {}},
                new int[]{0xFF0D0E12, 0xFFFFFFFF}));
        row.setOnFocusChangeListener((v, focused) -> {
            float s = focused ? FOCUS_SCALE : 1f;
            if (reducedMotion) { v.setScaleX(s); v.setScaleY(s); }
            else v.animate().scaleX(s).scaleY(s).setDuration(120).start();
        });
        final int index = rows.size();
        // The OK release that opened the menu must not also choose its first row: act only on a press made here.
        final boolean[] pressed = {false};
        row.setOnKeyListener((v, code, event) -> {
            boolean down = event.getAction() == KeyEvent.ACTION_DOWN;
            if (code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER || code == KeyEvent.KEYCODE_NUMPAD_ENTER) {
                if (down) {
                    if (event.getRepeatCount() == 0) pressed[0] = true;
                    v.setPressed(true);
                    return true;
                }
                v.setPressed(false);
                if (pressed[0]) { pressed[0] = false; popup.dismiss(); action.run(); }
                return true;
            }
            if (!down) return false;
            int to = next(index, rows.size(), code);
            if (to == index) return true;
            if (to >= 0) { rows.get(to).requestFocus(); return true; }
            return false;
        });
        row.setOnClickListener(v -> { popup.dismiss(); action.run(); });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(35));
        card.addView(row, lp);
        rows.add(row);
        return this;
    }

    /**
     * The row an arrow leads to from index among count rows: Up and Down stop at the ends, Left and Right stay.
     * -1 for any other key.
     */
    static int next(int index, int count, int keyCode) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_UP: return Math.max(0, index - 1);
            case KeyEvent.KEYCODE_DPAD_DOWN: return Math.min(count - 1, index + 1);
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_DPAD_RIGHT: return index;
            default: return -1;
        }
    }

    void setOnDismissListener(PopupWindow.OnDismissListener listener) { popup.setOnDismissListener(listener); }

    void dismiss() { popup.dismiss(); }

    /**
     * Over the item: above it when there is room (dock tiles sit low), else below, starting at its left edge and
     * kept inside the title-safe margins.
     */
    void show(View anchor, View root) {
        if (rows.isEmpty()) return;
        card.measure(View.MeasureSpec.makeMeasureSpec(dp(260), View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED);
        int width = dp(260), height = card.getMeasuredHeight(), gap = dp(8), margin = dp(46);
        int[] at = new int[2];
        anchor.getLocationInWindow(at);
        int left = Math.max(margin, Math.min(at[0], root.getWidth() - margin - width));
        int top = at[1] - gap - height >= dp(24) ? at[1] - gap - height
                : Math.min(at[1] + anchor.getHeight() + gap, root.getHeight() - height - dp(24));
        popup.showAtLocation(root, Gravity.NO_GRAVITY, left, top);
        if (!reducedMotion) {
            card.setAlpha(0f);
            card.setScaleX(0.96f);
            card.setScaleY(0.96f);
            card.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(160).start();
        }
        rows.get(0).requestFocus();
    }

    private StateListDrawable rowBackground() {
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_pressed}, round(0xFFD9DADE));
        states.addState(new int[]{android.R.attr.state_focused}, round(0xFFFFFFFF));
        states.addState(new int[]{}, new ColorDrawable(Color.TRANSPARENT));
        return states;
    }

    private GradientDrawable round(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(11));
        return d;
    }

    private int dp(float value) { return Math.round(value * density); }
}
