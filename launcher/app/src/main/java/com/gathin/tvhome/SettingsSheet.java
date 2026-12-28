package com.gathin.tvhome;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * The design's settings layout (screens 17 to 22), shared by Launcher settings and Apps in For you: a centred title, a live
 * preview or a large icon on the left, the list on the right. Pages stack: a row can open another page, Back returns
 * one page with focus on the row that opened it, and Back from the first page leaves.
 */
final class SettingsSheet extends FrameLayout {
    /** One page, built afresh each time it shows so its values are always current. */
    abstract static class Page {
        final String title;
        Page(String title) { this.title = title; }
        abstract void rows(SettingsSheet sheet);
        /** The preview or icon on the left; null leaves it empty. */
        View visual(SettingsSheet sheet) { return null; }
        /** The line under the visual; null for none. */
        String caption() { return null; }
    }

    enum Mark { NONE, NEXT, CHECK, LEAVES }

    private static final float FOCUS_SCALE = 1.035f;
    private static final int TEXT = 0xFFFFFFFF, TEXT_SUB = 0xB3FFFFFF, INK = 0xFF0D0E12, INK_SUB = 0xFF3A3C42;

    private final Runnable leave;
    private final boolean reducedMotion;
    private final float density;
    private final TextView title, caption;
    private final FrameLayout visualBox;
    private final LinearLayout list;
    private final ScrollView scroll;
    private final Deque<Page> pages = new ArrayDeque<>();
    private final Deque<Integer> returnTo = new ArrayDeque<>();
    private final List<View> rows = new ArrayList<>();
    private View checkedRow;

    SettingsSheet(Context context, boolean reducedMotion, Runnable leave) {
        super(context);
        this.leave = leave;
        this.reducedMotion = reducedMotion;
        density = context.getResources().getDisplayMetrics().density;
        setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xFF14223A, 0xFF0D1016, 0xFF1D2140}));
        setClipChildren(false);

        title = text(22, R.string.font_semibold, TEXT);
        title.setGravity(Gravity.CENTER);
        LayoutParams tp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.TOP);
        tp.topMargin = dp(32);
        addView(title, tp);

        LinearLayout left = new LinearLayout(context);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setGravity(Gravity.CENTER_HORIZONTAL);
        visualBox = new FrameLayout(context);
        // The previews' shadows fall outside both boxes.
        visualBox.setClipChildren(false);
        left.setClipChildren(false);
        left.addView(visualBox, new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        caption = text(15, R.string.font_regular, TEXT);
        caption.setSingleLine(false);
        caption.setMaxLines(3);
        caption.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(dp(400), LayoutParams.WRAP_CONTENT);
        cp.topMargin = dp(20);
        left.addView(caption, cp);
        // The visual is centred on x = 262dp, between the screen edge and the list.
        LayoutParams lp = new LayoutParams(dp(524), LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.LEFT);
        lp.topMargin = dp(116);
        addView(left, lp);

        scroll = new ScrollView(context);
        scroll.setClipChildren(false);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(OVER_SCROLL_NEVER);
        list = new LinearLayout(context);
        list.setOrientation(LinearLayout.VERTICAL);
        // Room for a focused row's 1.035 growth, which clipping to the padding would cut square.
        list.setClipToPadding(false);
        list.setPadding(dp(8), dp(8), dp(8), dp(24));
        scroll.addView(list);
        LayoutParams sp = new LayoutParams(dp(416), LayoutParams.MATCH_PARENT, Gravity.TOP | Gravity.LEFT);
        sp.leftMargin = dp(520);
        sp.topMargin = dp(75);
        addView(scroll, sp);
    }

    // ---- pages -------------------------------------------------------------------------------------

    void open(Page page) {
        if (!pages.isEmpty()) returnTo.push(focusedRow());
        pages.push(page);
        show(0);
    }

    /** One page back, focus on the row that opened the page; from the first page, leaves. */
    void back() {
        if (pages.size() <= 1) { leave.run(); return; }
        pages.pop();
        show(returnTo.isEmpty() ? 0 : returnTo.pop());
    }

    /** The same page again with current values, focus where it was. */
    void refresh() {
        show(focusedRow());
    }

    private void show(int focus) {
        Page page = pages.peek();
        if (page == null) return;
        title.setText(page.title);
        list.removeAllViews();
        rows.clear();
        checkedRow = null;
        page.rows(this);
        visualBox.removeAllViews();
        View visual = page.visual(this);
        if (visual != null) visualBox.addView(visual);
        String line = page.caption();
        caption.setText(line == null ? "" : line);
        caption.setVisibility(line == null ? GONE : VISIBLE);
        View target = checkedRow != null && focus == 0 ? checkedRow
                : rows.isEmpty() ? null : rows.get(Math.max(0, Math.min(focus, rows.size() - 1)));
        if (target != null) target.requestFocus();
        scroll.scrollTo(0, 0);
    }

    private int focusedRow() {
        for (int i = 0; i < rows.size(); i++) if (rows.get(i).hasFocus()) return i;
        return 0;
    }

    // ---- building a page ---------------------------------------------------------------------------

    void section(String label) {
        TextView v = text(12, R.string.font_semibold, TEXT_SUB);
        v.setText(label);
        v.setAllCaps(true);
        v.setLetterSpacing(0.06f);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(10);
        p.bottomMargin = dp(6);
        p.leftMargin = dp(9);
        list.addView(v, p);
    }

    void note(String value) {
        TextView v = text(14, R.string.font_regular, TEXT_SUB);
        v.setText(value);
        v.setSingleLine(false);
        v.setLineSpacing(dp(4), 1f);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(10);
        p.leftMargin = dp(9);
        list.addView(v, p);
    }

    /** A row: title, optional detail line under it, optional value at the end, and its mark. */
    View row(String name, String detail, String value, Mark mark, Runnable action) {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(36));
        row.setPadding(dp(11), dp(7), dp(11), dp(7));
        row.setFocusable(true);
        row.setClickable(true);
        row.setBackground(rowBackground());
        boolean enabled = action != null;
        row.setAlpha(enabled ? 1f : 0.25f);
        row.setFocusable(enabled);

        LinearLayout words = new LinearLayout(getContext());
        words.setOrientation(LinearLayout.VERTICAL);
        TextView head = text(16, R.string.font_medium, TEXT);
        head.setText(name);
        head.setTextColor(colors(TEXT, INK));
        // Before it is added: a child that copies its parent's state only after joining it can miss the focused state
        // a page opens with, and stays white on the white focused row.
        head.setDuplicateParentStateEnabled(true);
        words.addView(head);
        if (detail != null && !detail.isEmpty()) {
            TextView sub = text(12, R.string.font_regular, TEXT_SUB);
            sub.setText(detail);
            sub.setTextColor(colors(TEXT_SUB, INK_SUB));
            sub.setDuplicateParentStateEnabled(true);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            p.topMargin = dp(3);
            words.addView(sub, p);
        }
        words.setDuplicateParentStateEnabled(true);
        row.addView(words, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        if (value != null && !value.isEmpty()) {
            TextView end = text(15, R.string.font_regular, TEXT_SUB);
            end.setText(value);
            end.setTextColor(colors(0xCCFFFFFF, INK_SUB));
            end.setDuplicateParentStateEnabled(true);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            p.leftMargin = dp(12);
            row.addView(end, p);
        }
        String glyph = mark == Mark.NEXT ? "›" : mark == Mark.CHECK ? "✓" : mark == Mark.LEAVES ? "↗" : null;
        if (glyph != null) {
            TextView end = text(mark == Mark.NEXT ? 20 : 16, R.string.font_regular, TEXT);
            end.setText(glyph);
            end.setTextColor(colors(TEXT, INK));
            end.setDuplicateParentStateEnabled(true);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            p.leftMargin = dp(10);
            row.addView(end, p);
        }
        if (enabled) {
            row.setOnClickListener(v -> action.run());
            row.setOnFocusChangeListener((v, focused) -> {
                float s = focused ? FOCUS_SCALE : 1f;
                if (reducedMotion) { v.setScaleX(s); v.setScaleY(s); }
                else v.animate().scaleX(s).scaleY(s).setDuration(160).start();
            });
            // Left and Right stay on the row; Back is the host's (one page back).
            row.setOnKeyListener((v, code, event) -> event.getAction() == KeyEvent.ACTION_DOWN
                    && (code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT));
            rows.add(row);
            // The first checked row takes focus when a page opens: an app's weight before its category switches.
            if (mark == Mark.CHECK && checkedRow == null) checkedRow = row;
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(4);
        list.addView(row, lp);
        return row;
    }

    /**
     * A choice page (screens 21, 22): one row per label, the chosen one checked and focused when it opens; choosing
     * applies it and returns to the page before.
     */
    void choice(String name, String[] labels, int selected, java.util.function.IntConsumer apply) {
        open(new Page(name) {
            @Override void rows(SettingsSheet sheet) {
                for (int i = 0; i < labels.length; i++) {
                    final int index = i;
                    sheet.row(labels[i], null, null, i == selected ? Mark.CHECK : Mark.NONE, () -> {
                        apply.accept(index);
                        sheet.back();
                    });
                }
            }
        });
    }

    /** A large rounded icon for pages with no preview: 268dp at radius 56dp. */
    View icon(int drawable) {
        ImageView icon = new ImageView(getContext());
        icon.setImageResource(drawable);
        icon.setScaleType(ImageView.ScaleType.CENTER);
        return tile(icon);
    }

    /** The same tile holding app icons like a folder, up to nine; one app alone fills it. Each comes with its alpha. */
    View icons(List<Drawable> icons, List<Float> alphas) {
        int shown = Math.min(9, icons.size()), across = shown == 1 ? 1 : shown <= 4 ? 2 : 3;
        int size = dp(across == 1 ? 132 : across == 2 ? 84 : 58), gap = dp(across == 2 ? 22 : 18);
        LinearLayout folder = new LinearLayout(getContext());
        folder.setOrientation(LinearLayout.VERTICAL);
        folder.setGravity(Gravity.CENTER);
        LinearLayout line = null;
        for (int i = 0; i < shown; i++) {
            if (i % across == 0) {
                line = new LinearLayout(getContext());
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(across * size + (across - 1) * gap, size);
                if (i > 0) p.topMargin = gap;
                folder.addView(line, p);
            }
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(size, size);
            if (i % across > 0) p.leftMargin = gap;
            line.addView(picture(icons.get(i), alphas.get(i)), p);
        }
        return tile(folder);
    }

    /** Puts an app's icon in front of a row's words, without making the row taller. */
    void lead(View row, Drawable icon, float alpha) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(26), dp(26));
        p.rightMargin = dp(10);
        ((LinearLayout) row).addView(picture(icon, alpha), 0, p);
        row.setPadding(dp(9), dp(5), dp(11), dp(5));
    }

    /** Its own copy of the icon: one drawable cannot be drawn at two sizes. */
    private ImageView picture(Drawable icon, float alpha) {
        ImageView v = new ImageView(getContext());
        Drawable.ConstantState state = icon.getConstantState();
        v.setImageDrawable(state == null ? icon : state.newDrawable(getResources()));
        v.setAlpha(alpha);
        // Some apps ship a plain square: the same soft corners for all.
        v.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override public void getOutline(View view, android.graphics.Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), view.getWidth() * 0.2f);
            }
        });
        v.setClipToOutline(true);
        return v;
    }

    private View tile(View content) {
        GradientDrawable tile = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xFF3A4556, 0xFF2A3342});
        tile.setCornerRadius(dp(56));
        tile.setStroke(Math.max(1, dp(0.75f)), 0x24FFFFFF);
        content.setBackground(tile);
        content.setLayoutParams(new FrameLayout.LayoutParams(dp(268), dp(268)));
        return content;
    }

    private StateListDrawable rowBackground() {
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_pressed}, round(0xFFD9DADE));
        states.addState(new int[]{android.R.attr.state_focused}, round(0xFFFFFFFF));
        states.addState(new int[]{}, round(0x1AFFFFFF));
        return states;
    }

    private GradientDrawable round(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(10));
        return d;
    }

    private static ColorStateList colors(int rest, int focused) {
        return new ColorStateList(new int[][]{{android.R.attr.state_pressed}, {android.R.attr.state_focused}, {}},
                new int[]{focused, focused, rest});
    }

    private TextView text(float size, int font, int color) {
        TextView v = new TextView(getContext());
        v.setTextSize(size);
        v.setTextColor(color);
        v.setTypeface(UiFont.get(getContext(), font));
        v.setSingleLine(true);
        v.setEllipsize(TextUtils.TruncateAt.END);
        v.setIncludeFontPadding(false);
        return v;
    }

    int dp(float value) { return Math.round(value * density); }
}
