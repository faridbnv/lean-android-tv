package com.gathin.tvhome;

/**
 * What fills Home behind the dock, from the owner's wallpaper style (Appearance) and what Home can show now. The
 * default style keeps one rule: the focused suggestion's art while For you has something, otherwise the screensaver's
 * newest daily photo (already cached; Home never downloads), otherwise the soft glow. The lower apps always sit on the
 * glow (design screen 10).
 */
final class HomeBackground {
    enum Kind { ART, PHOTO, GLOW, PLAIN }

    private HomeBackground() {
    }

    static Kind pick(String style, boolean forYouOn, boolean hasSuggestions, boolean lowered, boolean photoAvailable) {
        if (HomeChoices.PLAIN.equals(style)) return Kind.PLAIN;
        if (HomeChoices.SOFT.equals(style) || lowered) return Kind.GLOW;
        if (forYouOn && hasSuggestions) return Kind.ART;
        return photoAvailable ? Kind.PHOTO : Kind.GLOW;
    }
}
