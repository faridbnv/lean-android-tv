# Changes

Versions before 3.4.2 were never published. They are listed so that you can see what was tried and why. "The TV" is a TCL S450G with
Android 11 and 2 GB of memory. The launcher began as [CleanYourTV](https://github.com/Gathin23/cleanyourtv) 3.1.

## 3.5.1

- `tools/cast.py` says whether phones can cast to the TV, by asking its Cast receiver what a phone asks. `--repair` brings casting back on
  Google's own devices when the setup wizard is off. The question was tried on the TCL and on another Cast device, the repair on neither
- Android 14: opening the player from Now playing no longer depends on whether that app is in the background
- Android 14: "Restart app" did nothing, because Android no longer lets an app end another one. It now opens App info with a hint
- CI starts the launcher on emulators with Android TV 8, 9, 10, 11, 12, 13 and 14, and PORTING.md explains which version numbers matter

## 3.5.0

- Hold Back for one second to start the screensaver, from Home and from inside an app. A short Back works as before and is not delayed.
  Holding the Settings button no longer does it: that button now always opens the panel
- Launcher settings → Date and calendars: the Gregorian and the Persian (Solar Hijri) calendar, on or off, for Home and for the screensaver
  apart. A preview beside the switches shows the result
- For you brings other suggestions when you come back to Home after ten minutes or more. Before, it showed the top of the same list until
  an app shared something new, which can take hours. What you have not seen yet comes first. Unfinished titles keep their places
- New suggestions that arrive while you are in the row now appear as soon as you leave it, not on the next visit to Home

## 3.4.3

- Pressing Home from two rows down, or Down and Up very quickly, no longer leaves the lower apps on top of For you
- The colour of a lower app no longer stays over the large picture and its title after you go down from the dock and up again
- The guides no longer judge smoothness by the share of late pictures. The same build gave 1% and 36% within an hour, with the same number
  of pictures drawn

## 3.4.2: the first public version

The same launcher as 3.4.1, made ready for other people's TVs. Installed on the TV on the day it was published.

- Neutral settings. Your own go in `launcher/personal`, outside git
- `devices/` with starting points for the TCL, and for Chromecasts from CleanYourTV's contributors
- The Solar Hijri date now follows its setting, `shamsi_date`, on Home and the screensaver. Off unless you switch it on
- Guides for adapting it, for people and for AI assistants

## 3.4.1

- "Choose apps" became an icon beside the row's dots, and its page shows the apps' icons
- Unfinished titles say how much time is left, and which episode
- An app set to "Show more" may have up to three unfinished titles in the row
- The page waits for the first complete list. Before, it could be missing apps right after Home had started

## 3.4.0

- Coming back to Home takes about 40 ms instead of 290 to 400 ms after a "running low" signal: Home no longer throws its tiles away
- Home says when an app that was switched off is on again
- A hint and "Restart app" for an app that was left twice within seconds
- New layout for the large picture, with a lighter change from one to the next

## 3.3.3

- Square covers sit under the panel. Shadows are no longer cut

## 3.3.2

- No more hitch when moving from the dock into the row: the heading is drawn once while it grows

## 3.3.1

- Moving along the dock no longer repaints the whole screen. The slowest tenth of the pictures took 10 to 12 ms to draw instead of 19 to 20 ms

## 3.3.0

- Pictures that are only shown live in graphics memory: about 8 MB less at rest, 14 to 28 MB less after browsing
- A hidden Home keeps only what it needs to return at once

## 3.2.0

- New design: a large picture for the suggestion in focus, one row, a glass dock, a control panel and an amber edit mode
- The screensaver with a daily photo, weather and what is playing
- "Apps in For you" with categories for every app that shares suggestions. New apps start switched off
- Settings pages with a live preview
