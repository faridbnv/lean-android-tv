package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** The weather corner: WMO codes to icons, Open-Meteo's answer, the request, and when a reading is shown or renewed. */
public class WeatherTest {
    private static final String ANSWER = "{\"latitude\":51.468272,\"longitude\":-0.11624,\"timezone\":\"Europe/London\","
            + "\"current_units\":{\"temperature_2m\":\"°C\"},"
            + "\"current\":{\"time\":\"2026-11-02T00:30\",\"interval\":900,\"temperature_2m\":3.4,\"weather_code\":61,\"is_day\":0}}";

    @Test public void wmoCodesMapToTheIconGroups() {
        assertEquals(Weather.Sky.CLEAR, Weather.sky(0));
        assertEquals(Weather.Sky.PARTLY, Weather.sky(1));
        assertEquals(Weather.Sky.PARTLY, Weather.sky(2));
        assertEquals(Weather.Sky.CLOUDY, Weather.sky(3));
        assertEquals(Weather.Sky.FOG, Weather.sky(45));
        assertEquals(Weather.Sky.FOG, Weather.sky(48));
        for (int code : new int[] {51, 55, 61, 65, 66, 67, 80, 82}) assertEquals(String.valueOf(code), Weather.Sky.RAIN, Weather.sky(code));
        for (int code : new int[] {71, 75, 77, 85, 86}) assertEquals(String.valueOf(code), Weather.Sky.SNOW, Weather.sky(code));
        for (int code : new int[] {95, 96, 99}) assertEquals(String.valueOf(code), Weather.Sky.THUNDER, Weather.sky(code));
        assertEquals("an unknown code still has an icon", Weather.Sky.CLOUDY, Weather.sky(42));
    }

    @Test public void clearAndPartlyHaveDayAndNightIcons() {
        assertEquals(R.drawable.ic_wx_clear_day, Weather.icon(Weather.Sky.CLEAR, true));
        assertEquals(R.drawable.ic_wx_clear_night, Weather.icon(Weather.Sky.CLEAR, false));
        assertEquals(R.drawable.ic_wx_partly_day, Weather.icon(Weather.Sky.PARTLY, true));
        assertEquals(R.drawable.ic_wx_partly_night, Weather.icon(Weather.Sky.PARTLY, false));
        assertEquals(R.drawable.ic_wx_rain, Weather.icon(Weather.Sky.RAIN, false));
        assertEquals(R.drawable.ic_wx_cloudy, Weather.icon(Weather.Sky.CLOUDY, true));
    }

    @Test public void parsesTheCurrentReading() {
        Weather.Reading reading = Weather.parse(ANSWER, 1000L);
        assertNotNull(reading);
        assertEquals(3.4, reading.celsius, 1e-9);
        assertEquals(61, reading.code);
        assertFalse(reading.day);
        assertEquals(1000L, reading.at);
        assertNull(Weather.parse("{\"current\":{\"is_day\":1}}", 0));
        assertNull(Weather.parse("not json", 0));
    }

    @Test public void theRequestSendsCityLevelCoordinatesAndTheZone() {
        assertEquals("https://api.open-meteo.com/v1/forecast?latitude=51.48&longitude=-0.12"
                        + "&current=temperature_2m,weather_code,is_day&timezone=Europe%2FLondon",
                Weather.url("51.47654", " -0.1207 ", "Europe/London"));
        assertNull(Weather.url("", "-0.12", "UTC"));
        assertNull(Weather.url("95", "10", "UTC"));
        assertNull(Weather.url("north", "west", "UTC"));
    }

    @Test public void temperaturesAreWholeDegreesWithoutMinusZero() {
        assertEquals("3°", Weather.temperature(3.4));
        assertEquals("4°", Weather.temperature(3.5));
        assertEquals("-2°", Weather.temperature(-2.4));
        assertEquals("0°", Weather.temperature(-0.4));
    }

    @Test public void aReadingIsRenewedAfterHalfAnHourAndHiddenAfterThree() {
        long now = 10 * 60 * 60_000L;
        Weather.Reading recent = new Weather.Reading(1, 0, true, now - 10 * 60_000L);
        Weather.Reading old = new Weather.Reading(1, 0, true, now - 31 * 60_000L);
        Weather.Reading stale = new Weather.Reading(1, 0, true, now - 3 * 60 * 60_000L - 1);
        Weather.Reading future = new Weather.Reading(1, 0, true, now + 60_000L);
        assertTrue(Weather.due(null, now));
        assertFalse(Weather.due(recent, now));
        assertTrue(Weather.due(old, now));
        assertTrue("the TV's clock was corrected backwards", Weather.due(future, now));
        assertTrue(Weather.fresh(old, now));
        assertFalse(Weather.fresh(stale, now));
        assertFalse(Weather.fresh(future, now));
        assertFalse(Weather.fresh(null, now));
    }
}
