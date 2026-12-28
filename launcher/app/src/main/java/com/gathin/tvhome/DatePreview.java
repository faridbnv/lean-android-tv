package com.gathin.tvhome;

import android.content.Context;
import android.graphics.Outline;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The left side of Date and calendars: Home's top right corner and the screensaver's clock, each cut out of a full
 * screen that the real code fills (Capsule, dream_clock), so a switch shows exactly what it does.
 */
final class DatePreview extends LinearLayout {
    private static final float HOME_SCALE = 0.8f, SCREENSAVER_SCALE = 0.6f;
    private final float density;

    DatePreview(Context context, boolean homeGregorian, boolean homePersian, boolean clockGregorian, boolean clockPersian) {
        super(context);
        density = context.getResources().getDisplayMetrics().density;
        setOrientation(VERTICAL);
        setClipChildren(false);

        FrameLayout home = new FrameLayout(context);
        home.setBackground(gradient(0xFF232845, 0xFF5C3F5A, 0xFFB86F55));
        new Capsule(context, home, homeGregorian, homePersian);
        card(home, Gravity.RIGHT, HOME_SCALE, 92, 0, R.string.settings_on_home);

        View clock = LayoutInflater.from(context).inflate(R.layout.dream_clock, this, false);
        clock.setBackground(gradient(0xFF14283A, 0xFF2C4A5C, 0xFF4B6A70));
        ClockScene.showDates(clock, clockGregorian, clockPersian);
        card(clock, Gravity.LEFT, SCREENSAVER_SCALE, 180, 18, R.string.settings_on_screensaver);
    }

    /** One corner of a 960x540dp screen in a rounded card 320dp wide, with its name under it. */
    private void card(View screen, int side, float scale, int height, int gap, int name) {
        FrameLayout card = new FrameLayout(getContext());
        card.setClipToOutline(true);
        card.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), 15 * density);
            }
        });
        card.setElevation(dp(12));
        screen.setPivotX(side == Gravity.RIGHT ? dp(960) : 0);
        screen.setPivotY(0);
        screen.setScaleX(scale);
        screen.setScaleY(scale);
        card.addView(screen, new FrameLayout.LayoutParams(dp(960), dp(540), Gravity.TOP | side));
        LayoutParams cp = new LayoutParams(dp(320), dp(height));
        cp.topMargin = dp(gap);
        addView(card, cp);

        TextView label = new TextView(getContext());
        label.setText(name);
        label.setTextSize(13);
        label.setTextColor(0xB3FFFFFF);
        label.setTypeface(UiFont.get(getContext(), R.string.font_regular));
        label.setIncludeFontPadding(false);
        LayoutParams lp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        lp.topMargin = dp(9);
        addView(label, lp);
    }

    private static GradientDrawable gradient(int... colors) {
        return new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, colors);
    }

    private int dp(float value) { return Math.round(value * density); }
}
