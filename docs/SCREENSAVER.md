# The screensaver

A clock with the date, a daily photo, the weather and what is playing. It is part of the launcher, but the launcher does not have to be your
Home: you can install it only for the screensaver.

## Use it

```bash
tools/tv.py 'settings put secure screensaver_components com.gathin.tvhome/.ClockDream; settings put secure screensaver_enabled 1; settings put secure screensaver_activate_on_sleep 1'
```

When it starts is Android's own "screen off" time. Set it in Launcher settings → Start and home → "Screensaver starts after"
(this needs `WRITE_SETTINGS`, see [PORTING.md](PORTING.md#9-permissions-and-buttons)), or here for ten minutes:

```bash
tools/tv.py 'settings put system screen_off_timeout 600000'
```

To see it now, hold Back for one second. On Home that always works. Inside other apps it needs the launcher's key helper (the accessibility
service `HomeKeyService`) with `key_filter` on, which is the default. Or use this. Some devices refuse the command without root:

```bash
tools/tv.py 'cmd dreams start-dreaming'
```

Google's own screensaver (`com.google.android.apps.tv.dreamx`) can be switched off once this one works. The TV's "When to
start" page belongs to it and disappears too, which is why the launcher has its own row for that.

## Settings

On the TV, Launcher settings → Date and calendars switches the Gregorian and the Persian calendar on or off, for the screensaver and for Home
apart. The rest is in your `launcher/personal/res/values/config.xml`:

| Setting | Effect |
| --- | --- |
| `latitude`, `longitude` | The weather. Empty: none is fetched or shown |
| `clock_glow` | `false`: plain black behind the clock while there is no photo |
| `clock_wallpaper` | Shows Home's wallpaper behind the clock instead of the daily photo |
| `shamsi_date` | Adds the Persian (Solar Hijri) date, until you choose on the TV |

## OLED screens

**The clock does not move.** That was a choice for an LCD television. On an OLED it can burn in over time. Before you use it on
one, make the text block move now and then: `ClockScene` already has a step each minute (`tick`), and `placeClock()` is where the
position belongs. Until then use a dimmer or moving screensaver, or a short time until the TV switches off.

## What it fetches

Only while it runs: one photo a day (Wikimedia Commons' Picture of the Day, landscape only), and the weather at most every 30
minutes (Open-Meteo). It keeps up to 20 photos, 16 MB at most, so it also works without internet. Weather older than three hours is hidden.
See [SECURITY.md](../SECURITY.md).

Every photo shows its title, author and licence. **Keep that line if you change the design**: most of these licences require it.

## Where the code is

| Class | Does |
| --- | --- |
| `ClockDream` | The Android screensaver itself |
| `ClockActivity` | The same picture as a normal screen, for when the system cannot start a screensaver |
| `ClockScene` | Clock, date and glow |
| `DreamExtras` | Photo, credit, weather corner and Now playing card |
| `DailyPhotos`, `Weather` | Fetching and keeping |
| `SafeHttps` | The rules for every connection |

## Why it is light

One tick a minute and no animation between photos, apart from a fade of about a second every five minutes. Slowly moving pictures look nice and keep a
weak graphics chip busy all night. If yours is stronger, measure before you add them.

It cannot run in a process of its own on Android 11: the app crashes. We tried.
