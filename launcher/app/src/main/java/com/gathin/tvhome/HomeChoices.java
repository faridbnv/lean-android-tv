package com.gathin.tvhome;

import android.content.SharedPreferences;

/**
 * Owner choices added with the concept B settings, kept in Config.SETTINGS_NAME beside the older ones: the
 * wallpaper style (Appearance). A missing value keeps the theme's default.
 */
final class HomeChoices {
    static final String WALLPAPER_KEY = "wallpaper_style";
    /** The idle clock choice of 3.2-concept-b.7 to .19, replaced by Android's screensaver; only cleared on reset. */
    static final String OLD_IDLE_CLOCK_KEY = "home_idle_clock_minutes";
    /**
     * Suggestions and photos (the stored value stays "art"): suggestion art fills the hero, or the screensaver's daily
     * photo when For you has nothing (HomeBackground); Soft colour keeps only the ambient glow; Plain is the dark
     * surface alone.
     */
    static final String ART = "art", SOFT = "soft", PLAIN = "plain";
    static final String[] WALLPAPERS = {ART, SOFT, PLAIN};

    private HomeChoices() {
    }

    static String wallpaper(SharedPreferences prefs) {
        String value = prefs.getString(WALLPAPER_KEY, ART);
        return indexOf(WALLPAPERS, value) >= 0 ? value : ART;
    }

    /** Where value sits among the offered choices, for the choice page's check mark; -1 when it is not one of them. */
    static int indexOf(int[] values, int value) {
        for (int i = 0; i < values.length; i++) if (values[i] == value) return i;
        return -1;
    }

    static int indexOf(String[] values, String value) {
        for (int i = 0; i < values.length; i++) if (values[i].equals(value)) return i;
        return -1;
    }
}
