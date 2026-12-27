package com.gathin.tvhome;

import android.content.Context;
import android.graphics.Typeface;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.style.MetricAffectingSpan;

/**
 * Persian words inside a line set in another face: Vazirmatn (res/font/vazirmatn_400) with no
 * letter spacing, which would pull the joined letters apart. Works from minSdk 26, unlike TypefaceSpan(Typeface).
 */
final class PersianText extends MetricAffectingSpan {
    private final Typeface face;

    private PersianText(Typeface face) {
        this.face = face;
    }

    /** text with its first occurrence of persian set in Vazirmatn; text unchanged when persian is not in it. */
    static CharSequence styled(Context context, String text, String persian) {
        int start = persian.isEmpty() ? -1 : text.indexOf(persian);
        if (start < 0) return text;
        SpannableString styled = new SpannableString(text);
        styled.setSpan(new PersianText(context.getResources().getFont(R.font.vazirmatn_400)), start,
                start + persian.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return styled;
    }

    @Override public void updateMeasureState(TextPaint paint) { apply(paint); }
    @Override public void updateDrawState(TextPaint paint) { apply(paint); }

    private void apply(TextPaint paint) {
        paint.setTypeface(face);
        paint.setLetterSpacing(0f);
    }
}
