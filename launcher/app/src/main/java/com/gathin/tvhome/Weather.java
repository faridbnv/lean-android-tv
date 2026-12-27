package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * The screensaver's weather corner: one icon and the temperature, from Open-Meteo (no account, no key). Only the
 * city-level coordinates in config.xml and the TV's time-zone id are sent, and only while the screensaver runs.
 */
final class Weather {
    /** A reading is refreshed after half an hour, and hidden once it is three hours old. */
    static final long REFRESH_MS = 30 * 60_000L, STALE_MS = 3 * 60 * 60_000L;
    private static final int MAX_BYTES = 16 * 1024;
    private static final String PREFS = "dream_weather";

    enum Sky { CLEAR, PARTLY, CLOUDY, FOG, RAIN, SNOW, THUNDER }

    static final class Reading {
        final double celsius;
        final int code;
        final boolean day;
        /** When it was fetched, System.currentTimeMillis(). */
        final long at;

        Reading(double celsius, int code, boolean day, long at) {
            this.celsius = celsius;
            this.code = code;
            this.day = day;
            this.at = at;
        }
    }

    private Weather() {
    }

    /** The request, or null without usable coordinates. Coordinates are rounded to two decimals (about 1 km). */
    static String url(String latitude, String longitude, String zone) {
        try {
            double lat = Double.parseDouble(latitude.trim()), lon = Double.parseDouble(longitude.trim());
            if (Math.abs(lat) > 90 || Math.abs(lon) > 180) return null;
            return String.format(Locale.ROOT, "https://api.open-meteo.com/v1/forecast?latitude=%.2f&longitude=%.2f"
                            + "&current=temperature_2m,weather_code,is_day&timezone=%s", lat, lon,
                    URLEncoder.encode(zone == null || zone.isEmpty() ? "GMT" : zone, StandardCharsets.UTF_8.name()));
        } catch (RuntimeException | java.io.UnsupportedEncodingException e) {
            return null;
        }
    }

    /** Open-Meteo's answer, or null when it lacks the current temperature or weather code. */
    static Reading parse(String json, long now) {
        try {
            JSONObject current = new JSONObject(json).getJSONObject("current");
            if (!current.has("temperature_2m") || !current.has("weather_code")) return null;
            return new Reading(current.getDouble("temperature_2m"), current.getInt("weather_code"),
                    current.optInt("is_day", 1) == 1, now);
        } catch (Exception e) {
            return null;
        }
    }

    /** WMO weather interpretation codes, grouped into the icons the corner has. */
    static Sky sky(int code) {
        if (code == 0) return Sky.CLEAR;
        if (code == 1 || code == 2) return Sky.PARTLY;
        if (code == 45 || code == 48) return Sky.FOG;
        if (code >= 51 && code <= 67 || code >= 80 && code <= 82) return Sky.RAIN;
        if (code >= 71 && code <= 77 || code == 85 || code == 86) return Sky.SNOW;
        if (code >= 95 && code <= 99) return Sky.THUNDER;
        return Sky.CLOUDY;   // 3, and anything a newer model adds
    }

    static int icon(Sky sky, boolean day) {
        switch (sky) {
            case CLEAR: return day ? R.drawable.ic_wx_clear_day : R.drawable.ic_wx_clear_night;
            case PARTLY: return day ? R.drawable.ic_wx_partly_day : R.drawable.ic_wx_partly_night;
            case FOG: return R.drawable.ic_wx_fog;
            case RAIN: return R.drawable.ic_wx_rain;
            case SNOW: return R.drawable.ic_wx_snow;
            case THUNDER: return R.drawable.ic_wx_thunder;
            default: return R.drawable.ic_wx_cloudy;
        }
    }

    /** "3°", "-2°"; never "-0°". */
    static String temperature(double celsius) {
        long rounded = Math.round(celsius);
        return (rounded == 0 ? 0 : rounded) + "°";
    }

    /** Time for a new reading: none yet, half an hour old, or from the future (the TV's clock was corrected). */
    static boolean due(Reading reading, long now) {
        return reading == null || now - reading.at >= REFRESH_MS || reading.at > now;
    }

    /** Still worth showing: at most three hours old. */
    static boolean fresh(Reading reading, long now) {
        return reading != null && reading.at <= now && now - reading.at <= STALE_MS;
    }

    static Reading load(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (!prefs.contains("at")) return null;
        return new Reading(Double.longBitsToDouble(prefs.getLong("celsius", 0)), prefs.getInt("code", 3),
                prefs.getBoolean("day", true), prefs.getLong("at", 0));
    }

    static void save(Context context, Reading reading) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putLong("celsius", Double.doubleToLongBits(reading.celsius)).putInt("code", reading.code)
                .putBoolean("day", reading.day).putLong("at", reading.at).apply();
    }

    /** A new reading, or null offline or without coordinates. Off the main thread only. */
    static Reading fetch(Context context, long now) {
        String url = url(context.getString(R.string.latitude), context.getString(R.string.longitude),
                java.util.TimeZone.getDefault().getID());
        if (url == null) return null;
        try {
            byte[] body = SafeHttps.get(url, "application/json", MAX_BYTES);
            Reading reading = body == null ? null : parse(new String(body, StandardCharsets.UTF_8), now);
            if (reading != null) save(context, reading);
            return reading;
        } catch (Exception offline) {
            return null;
        }
    }
}
