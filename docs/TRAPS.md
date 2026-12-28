# Traps

Things that went wrong, or nearly did, and what to do instead. **TCL** marks what we saw on the TCL S450G with Android 11 and what may be special to it.
**Reported** marks what others wrote and we did not see ourselves.

## Losing the TV

| Trap | Do this |
| --- | --- |
| Old Home off before the new one works: black screen | Install, open, test, then switch off. `build-and-install.sh` keeps that order |
| Setup wizard left on after Google's Home is off: it takes over Home and may crash in a loop (reported, Google TV 14) | Switch it off as well, after the next line |
| Setup wizard switched off while it owns the Wi-Fi: the network is deleted, and adb with it (reported on Chromecasts) | Check `dumpsys wifi \| grep -o 'cname=[^ ]*'`. Forget and rejoin the network first |
| Setup wizard off on a Google device: casting stops after the next restart (reported) | Choose first: [CHROMECAST.md](CHROMECAST.md#casting-or-your-own-home). `tools/cast.py` shows it before a phone does |
| A core package switched off: the TV may not start (reported) | [The list](SWITCHING-OFF.md#never). The tool refuses the ones it knows |
| `pm uninstall --user 0` on a system app: hard to get back | Only ever `pm disable-user` |
| `set-home-activity` answers "Success" and changes nothing | Ask who is Home afterwards, and restart once |
| Restart right after a change: it may not be saved yet | Wait 15 seconds |
| Factory, test or engineering apps can change panel settings for good | Never open them |

## Installing

| Trap | Do this |
| --- | --- |
| **TCL**: Android's system process crashed 2 to 13 seconds after an app was installed, three times, and Android restarted. Not caused by our app: it also happened after another app's update | Wait. It comes back by itself. Check afterwards that Home, helper and settings are still there |
| Installing over Home while someone watches: their app may close | Look at what is in front first |
| A new APK switches the accessibility helper off, so remote buttons stop | Install with the script, or switch it on again. `restore_key_services` helps only with `WRITE_SECURE_SETTINGS` |
| `am force-stop com.gathin.tvhome` does the same | Start Home again, then check the helper |
| **TCL**: after replacing Home, its new window did not count as covering the screen, and the old app stayed visible behind it | Home now says it covers the screen each time it opens (`setTranslucent(false)`) |
| Another signature: "INSTALL_FAILED_UPDATE_INCOMPATIBLE" | Same computer, same `debug.keystore`. Keep a copy |
| The first minutes after an install are slow | Do not measure then |

## Apps that come back

| Trap | Do this |
| --- | --- |
| An update to a system app switches it on again | Home tells you. `check.py --fix` repairs it |
| Blocking background work (`RUN_ANY_IN_BACKGROUND`) or the maker's automatic start does not hold it | Switch it off, nothing less |
| A firmware update can bring back everything, the old Home too | Check after every one |
| Removing an app from your list does not switch it on | `pm enable --user 0 <package>` |

## Connecting

| Trap | Do this |
| --- | --- |
| The question on the TV is not seen, and the computer waits | Look at the TV |
| Some TVs accept one adb connection at a time, so two tools block each other | Use one. Close the other with `adb disconnect` |
| The TV's address changes | Give it a fixed one in the router, or look again |
| Port 5555 closes at each restart on newer Google devices (reported) | [CHROMECAST.md](CHROMECAST.md#connect) |
| macOS: "No route to host" although the TV is on | Allow your terminal app under Privacy & Security → Local Network |
| Debugging stays on for months | Switch both kinds off, restart, check with `adb-closed.py` |

## Testing

| Trap | Do this |
| --- | --- |
| A key sent by adb works and the remote's does not. They take different ways through Android | Test every button by hand |
| A long press sent by adb did not open the menu for us | `input keyevent MENU` opens a tile's menu |
| A test script that is one key off changes the owner's settings | Compare the settings before and after |
| Putting back a saved sound level while something plays: suddenly loud in a room with people | Test muted. Read the level again before you write it |
| TV Settings is see-through, so Home never stops behind it | Test "return to Home" with a normal app such as the Play Store |
| Screenshots show accounts, names and what is watched | Look at each one, then delete it |
| "Restart fixed it" hides what was wrong | Look at `logcat` and `dumpsys activity exit-info <package>` first |

## Measuring

See also [the numbers that mislead](MEMORY-AND-SPEED.md#numbers-that-mislead).

| Trap | Do this |
| --- | --- |
| Two things happened together, so one must have caused the other. We blamed TCL's reporting app for the crashes until one came without it | Try it with and without, more than once |
| Different keys, different result | The same script for both |
| Something playing during one of two runs | Pause everything |
| The TV was just switched on: apps are updating and indexing | Wait ten minutes |

## Writing the app

| Trap | Do this |
| --- | --- |
| `clipChildren="false"` on a parent of something that moves repaints the whole screen | Clip, with padding for growth and shadow |
| Clipping without that padding cuts off shadows and the focus ring | Leave room for 1.12× and the shadow |
| Elevation on a direct child of the root | Do not |
| Android's "running low" signal comes with much memory free | Look at the free memory yourself |
| Dropping pictures to save memory makes every return to Home slow | Drop only when it is really tight |
| The screensaver in its own process crashes on Android 11 | Same process |
| From SDK 30, apps cannot see other apps without `<queries>` or `QUERY_ALL_PACKAGES` | Declare it, and test with an app that has no tile |
| From Android 14, an app cannot end another one, and a player in the background opens only if the app on screen lends it its right to (`NowPlaying.send`) | Read "behavior changes" for every version you say you support |
| Drawing 4K pictures for a 1080p interface | Load the size you show |
| Text set to one direction: titles in other scripts look broken | Let the first strong letter decide |
| Old time-zone data on a TV can show the wrong hour for places that changed their rules | Compare with a phone. Choose another zone with the same time |
| TVs without a clock battery start in 1970 | Hide the clock until the time is plausible |
| Suggestions seem old | The apps decide when they renew them. Home cannot ask |
| **TCL**: an app frozen in the background can fail when it is asked to renew | Open the app once |

## Buttons

| Trap | Do this |
| --- | --- |
| After Google's Home is off, app buttons such as YouTube do nothing | `app_keys` in `config.xml` |
| Several buttons send the same keycode | Use the scancode: `scan:<number>:<package>` |
| `getevent` prints hexadecimal, `config.xml` wants decimal | Convert it |
| A helper that filters keys can stop held sound keys from repeating (reported on several TVs) | `key_filter` false, or live without the mapped buttons |
| One press changes the sound by two steps (reported on a TCL) | `consume_volume_keys` true |

## Privacy

| Trap | Do this |
| --- | --- |
| Making a private repository public also publishes its whole history | Start a new one from chosen files |
| Your city is in the coordinates, the time zone, the weather test, the commit's time and the screenshot | Search for all of them |
| Your APK contains your settings | Share source, not APKs |
| Your commit carries your name, e-mail and computer's name | Use GitHub's no-reply address. Check with `git log --format=fuller` |
