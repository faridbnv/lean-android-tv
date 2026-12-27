package com.gathin.tvhome;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.Typeface;
import android.graphics.fonts.Font;
import android.graphics.fonts.FontFamily;
import android.os.Build;
import android.util.TypedValue;
import android.widget.TextView;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * The typeface behind one of the font_* strings in res/values/fonts.xml. A bundled Inter weight gets Vazirmatn as
 * its fallback for Persian and Arabic (Android 10+; earlier, the system's Arabic font fills in), so a mixed title
 * such as "بخش 12 (Example)" is set in both design faces. A locale that names a system family instead
 * (values-vi, #833) gets that family. Built once per process and font: building a Typeface reads the font files.
 */
final class UiFont {
    private static final Map<String, Typeface> made = new HashMap<>();
    private static FontFamily persian;

    private UiFont() {}

    static synchronized Typeface get(Context context, int fontString) {
        Resources res = context.getResources();
        TypedValue value = new TypedValue();
        res.getValue(fontString, value, true);
        String name = String.valueOf(value.string);
        int style = fontString == R.string.font_bold && !name.startsWith("res/") ? Typeface.BOLD : Typeface.NORMAL;
        String key = name + '/' + style;   // values-vi names one system family for several weights
        Typeface known = made.get(key);
        if (known != null) return known;
        Typeface face;
        if (!name.startsWith("res/")) {
            face = Typeface.create(name, style);
        } else {
            face = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ? withPersian(res, value.resourceId) : null;
            if (face == null) face = res.getFont(value.resourceId);
        }
        made.put(key, face);
        return face;
    }

    /** For layouts that can show Persian or Arabic: the same face as get(), with the Vazirmatn fallback. */
    static void apply(TextView view, int fontString) {
        view.setTypeface(get(view.getContext(), fontString));
    }

    /** The Inter weight, then Vazirmatn at the nearest of its weights, then the system's own fallbacks. */
    @androidx.annotation.RequiresApi(Build.VERSION_CODES.Q)
    private static Typeface withPersian(Resources res, int fontRes) {
        try {
            if (persian == null) {
                persian = new FontFamily.Builder(new Font.Builder(res, R.font.vazirmatn_400).build())
                        .addFont(new Font.Builder(res, R.font.vazirmatn_500).build())
                        .addFont(new Font.Builder(res, R.font.vazirmatn_700).build())
                        .build();
            }
            Font latin = new Font.Builder(res, fontRes).build();   // its weight is read from the file's OS/2 table
            return new Typeface.CustomFallbackBuilder(new FontFamily.Builder(latin).build())
                    .addCustomFallback(persian)
                    .setStyle(latin.getStyle())
                    .build();
        } catch (IOException | RuntimeException unreadable) {
            return null;
        }
    }
}
