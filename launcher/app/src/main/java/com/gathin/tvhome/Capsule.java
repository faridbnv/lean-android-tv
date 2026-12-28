package com.gathin.tvhome;

import android.content.Context;
import android.graphics.Outline;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.TextView;

/**
 * Home's top-right capsule: the time, the playing track's cover and title while a player is shown, and the panel
 * toggle. Under it, one quiet date line (Gregorian · Shamsi). Neither is a focus target, and both sit in the root
 * frame rather than in a layout flow, so nothing on Home can be pushed by them.
 */
final class Capsule {
    private final Context context;
    private final LinearLayout pill;
    private final ImageView cover;
    private final TextView title;
    private final View divider;
    private final TextClock time;
    private final TextView date;
    /** Launcher settings, Date and calendars: either date, both, or none. */
    private final boolean gregorianDate, shamsiDate;
    private boolean timeValid = true, editing, panelOpen, lowered;
    private NowPlaying.Track track;
    private String coverKey;

    Capsule(Context context, FrameLayout root, boolean gregorianDate, boolean shamsiDate) {
        this.context = context;
        this.gregorianDate = gregorianDate;
        this.shamsiDate = shamsiDate;
        pill = new LinearLayout(context);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable glass = new GradientDrawable();
        glass.setColor(context.getColor(R.color.glass_capsule));
        glass.setCornerRadius(dp(15));
        glass.setStroke(Math.max(1, dp(0.75f)), context.getColor(R.color.glass_rim));
        pill.setBackground(glass);
        pill.setFocusable(false);
        pill.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);

        cover = new ImageView(context);
        cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        cover.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline outline) { outline.setOval(0, 0, view.getWidth(), view.getHeight()); }
        });
        cover.setClipToOutline(true);
        pill.addView(cover, new LinearLayout.LayoutParams(dp(21), dp(21)));

        title = text(13, R.string.font_regular, 0xFFFFFFFF);
        title.setMaxWidth(dp(180));
        title.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-2, -2);
        tp.leftMargin = dp(8);
        pill.addView(title, tp);

        divider = new View(context);
        divider.setBackgroundColor(0x33FFFFFF);
        LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(Math.max(1, dp(1)), dp(16));
        dp.leftMargin = dp(10);
        pill.addView(divider, dp);

        time = new TextClock(context);
        time.setFormat12Hour("h:mm a");
        time.setFormat24Hour("HH:mm");
        time.setTextSize(15f);   // one step over the design's 13.5: read from the sofa
        time.setTextColor(0xFFFFFFFF);
        time.setTypeface(UiFont.get(context, R.string.font_medium));
        time.setIncludeFontPadding(false);
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(-2, -2);
        mp.leftMargin = dp(10);
        pill.addView(time, mp);

        ImageView toggle = new ImageView(context);
        toggle.setImageResource(R.drawable.ic_panel_toggle);
        toggle.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        toggle.setContentDescription(context.getString(R.string.panel_toggle));
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(dp(22), dp(22));
        gp.leftMargin = dp(8);
        pill.addView(toggle, gp);

        FrameLayout.LayoutParams pl = new FrameLayout.LayoutParams(-2, dp(30), Gravity.TOP | Gravity.RIGHT);
        pl.topMargin = dp(28);
        pl.rightMargin = dp(46);
        root.addView(pill, pl);

        // 15sp at 92% with a firmer shadow: the design's 12sp at 80% was hard to read on a TV, over bright art.
        date = text(15, R.string.font_regular, 0xEBFFFFFF);
        date.setEllipsize(TextUtils.TruncateAt.END);
        // The padding holds the shadow (a view is clipped at its bounds); the margins below take it back.
        date.setShadowLayer(dp(3), 0, dp(1), 0xCC000000);
        date.setPadding(dp(4), dp(4), dp(4), dp(4));
        date.setMaxWidth(dp(380 + 8));
        date.setFocusable(false);
        date.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams dl = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.RIGHT);
        dl.topMargin = dp(28 + 30 + 6 - 4);
        dl.rightMargin = dp(46 - 4);
        root.addView(date, dl);
        showTrack();
        refreshDate();
    }

    /** The pill itself, for a menu that hangs under the capsule. */
    View view() { return pill; }

    /** Shows or clears the playing track; the cover is read through the player tile's own image loader and cache. */
    void bind(NowPlaying.Track value, ShelfImages images) {
        track = value;
        showTrack();
        if (value == null) { coverKey = null; cover.setTag(null); return; }
        if (value.art != null) {
            coverKey = null; cover.setTag(null);
            cover.setImageBitmap(value.art);
        } else {
            String key = value.controller.getPackageName() + "\n" + value.artUri;
            if (!key.equals(coverKey)) cover.setImageResource(R.drawable.ic_np_music);
            coverKey = key;
            if (!value.artUri.isEmpty()) images.load(value.controller.getPackageName(), value.artUri, cover);
            else cover.setTag(null);
        }
        if (!TextUtils.equals(title.getText(), value.title)) title.setText(value.title);
    }

    /** Until the TV knows the real time (no clock battery) neither the time nor the date is shown. */
    void setTimeValid(boolean valid) {
        timeValid = valid;
        time.setVisibility(valid ? View.VISIBLE : View.INVISIBLE);
        showDate();
    }

    /** Edit and reorder modes use the top of the screen: the capsule steps aside without moving anything. */
    void setEditing(boolean value) {
        editing = value;
        pill.setVisibility(value ? View.INVISIBLE : View.VISIBLE);
        showDate();
    }

    /** Browsing the lower apps lifts the dock into this corner (screen 10): capsule and date fade, keeping their room. */
    void setLowered(boolean value) {
        if (lowered == value) return;
        lowered = value;
        pill.animate().cancel();
        pill.animate().alpha(value ? 0f : 1f).setDuration(160).start();
        showDate();
    }

    /** The panel opens over the date line's place: it fades out, keeping its room. */
    void setPanelOpen(boolean value) {
        panelOpen = value;
        showDate();
    }

    /** Re-reads today's date: called with the minute tick, on resume and when the TV's time or zone changes. */
    void refreshDate() {
        String gregorian = !gregorianDate ? "" : DateFormat.format(context.getString(R.string.date_format_home), System.currentTimeMillis()).toString();
        String shamsi = shamsiDate ? HomeDate.isolate(Shamsi.today()) : "";
        String text = HomeDate.compose(gregorian, shamsi);
        if (!TextUtils.equals(date.getText(), text)) date.setText(PersianText.styled(context, text, shamsi));
    }

    private void showTrack() {
        boolean playing = track != null;
        int visibility = playing ? View.VISIBLE : View.GONE;
        cover.setVisibility(visibility);
        title.setVisibility(visibility);
        divider.setVisibility(visibility);
        ((LinearLayout.LayoutParams) time.getLayoutParams()).leftMargin = playing ? dp(10) : dp(14);
        pill.setPaddingRelative(playing ? dp(5) : 0, 0, dp(4), 0);
        time.requestLayout();
    }

    private void showDate() {
        float alpha = timeValid && !editing && !panelOpen && !lowered ? 1f : 0f;
        date.animate().cancel();
        date.animate().alpha(alpha).setDuration(160).start();
    }

    private TextView text(float size, int font, int color) {
        TextView view = new TextView(context);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTypeface(UiFont.get(context, font));
        view.setSingleLine(true);
        view.setIncludeFontPadding(false);
        return view;
    }

    private int dp(float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
