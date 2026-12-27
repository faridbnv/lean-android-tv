# Privacy and security

## What the launcher sends

No account, no advertising, no statistics, no server of ours. It connects only to show pictures and the weather:

| Where | What is sent | When |
| --- | --- | --- |
| Picture addresses given by your own apps (YouTube, Google and others) | The request for that picture | When a suggestion is shown |
| `api.wikimedia.org`, `upload.wikimedia.org`, `thumb.wikimedia.org` | A date, then the request for that photo | Only while the screensaver runs |
| `api.open-meteo.com` | The coordinates you set, rounded to about 1 km, and the TV's time zone | Only while the screensaver runs, at most every 30 minutes, and only if you set coordinates |

As with any connection, those servers see your internet address. `SafeHttps.java` handles all of it: encrypted connections only,
no addresses inside your home network, short timeouts, size limits, no cookies.

To send nothing at all: leave the coordinates empty, switch off For you in Launcher settings, and choose another
screensaver.

## What it can read

| Permission | Why |
| --- | --- |
| TV listings (`READ_TV_LISTINGS`) | The suggestions and "Continue watching" your apps share. It stays on the TV |
| Notification access, if you allow it | Android asks for this to show what is playing. The launcher reads media sessions, not notification text |
| Accessibility service, if you allow it | The remote's Home, Settings and app buttons. It sees key presses; it does not read the screen's text |
| List of all apps | To draw the tiles and to notice when an app you switched off is on again |
| Location, if you allow it | Android asks for this to show the Wi-Fi name. The position itself is not used |
| Change settings, if you allow it | The time before the screensaver starts, and keeping its own remote helper switched on |

`ResumeProbeReceiver` writes a report for finding faults, and only on a command sent by adb. **The report says what was
watched.** Delete it afterwards and never share it.

## Debugging (adb) is a door into your TV

- Port 5555 is not encrypted. Anyone in your network whom the TV trusts can control it and see its screen.
- Accept the question on the TV only for your own computer. Do not use it in a shared or public network, and never open the
  port to the internet.
- When you are done, switch off USB debugging **and** Wireless debugging, then restart the TV. Check it with
  `python3 tools/adb-closed.py <TV address>`.
- `tools/adbkey` is a key to your TV. The same is true of `~/.android/adbkey`. Never share or commit them.

## Before you share anything about your TV

Screenshots, `dumpsys`, `logcat` and `getprop` output can contain your name, e-mail address, profile pictures, Wi-Fi name, IP and
MAC addresses, serial number, what you watch, your apps, your city and your time zone. So can commit messages, picture
metadata, and file paths such as `/Users/<your name>/…`.

- Keep your values in `launcher/personal/` and dumps in `backup/`. Git ignores both.
- **An APK you built contains your coordinates and dock**, and your signature. Do not publish it.
- Git keeps everything ever committed, with your name, e-mail address and time zone. Making a private repository public also
  makes its whole history public. If in doubt, start a new repository, as we did.

## Reporting a problem

Use "Report a vulnerability" on this repository's Security page on GitHub, not a public issue. Leave out personal data. This is a
hobby project: there is no promised reply time.
