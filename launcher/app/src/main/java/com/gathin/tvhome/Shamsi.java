package com.gathin.tvhome;

import java.util.Calendar;

/** Solar Hijri (Shamsi) date in Persian script, without ICU: the arithmetic is small and stable. */
final class Shamsi {

    private static final String[] MONTHS = {"فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
            "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"};

    private Shamsi() {
    }

    /** Today, e.g. "۱۱ آبان ۱۴۰۵". Drawn in Vazirmatn (res/font/vazirmatn_*). */
    static String today() {
        Calendar c = Calendar.getInstance();
        return persian(toJalali(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH)));
    }

    /** {year, month, day} as Persian day, month name and year. */
    static String persian(int[] jalali) {
        return digits(jalali[2]) + " " + MONTHS[jalali[1] - 1] + " " + digits(jalali[0]);
    }

    /** Western digits to Persian ones (U+06F0 to U+06F9). */
    static String digits(int value) {
        char[] chars = Integer.toString(value).toCharArray();
        for (int i = 0; i < chars.length; i++) if (chars[i] >= '0' && chars[i] <= '9') chars[i] = (char) ('\u06F0' + chars[i] - '0');
        return new String(chars);
    }

    /** Gregorian to Jalali, the 33-year-cycle algorithm used by jalaali-js. Returns {year, month, day}. */
    static int[] toJalali(int gy, int gm, int gd) {
        int[] monthStart = {0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334};
        int gy2 = gm > 2 ? gy + 1 : gy;
        int days = 355666 + 365 * gy + (gy2 + 3) / 4 - (gy2 + 99) / 100 + (gy2 + 399) / 400 + gd + monthStart[gm - 1];
        int jy = -1595 + 33 * (days / 12053);
        days %= 12053;
        jy += 4 * (days / 1461);
        days %= 1461;
        if (days > 365) {
            jy += (days - 1) / 365;
            days = (days - 1) % 365;
        }
        int jm, jd;
        if (days < 186) {
            jm = 1 + days / 31;
            jd = 1 + days % 31;
        } else {
            jm = 7 + (days - 186) / 30;
            jd = 1 + (days - 186) % 30;
        }
        return new int[]{jy, jm, jd};
    }
}
