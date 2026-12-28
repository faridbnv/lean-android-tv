# Adapting this to your TV

This is the whole job in order. Do not skip steps 1 and 3, and do one kind of change at a time, with some days of normal use between
them if you can. If something breaks, you then know what did it.

Commands with `tools/tv.py '…'` run on the TV. On Windows, use Git Bash, or the `.ps1` twin of each script in PowerShell. Set its address once per terminal: `export TV_HOST=192.168.1.50`.

## What applies to your device

| Part | TCL Google/Android TV | Another make of TV | Chromecast, Google TV Streamer, box |
| --- | --- | --- | --- |
| The launcher and screensaver | Yes | Yes, with your own `config.xml` | Yes, without inputs and Live TV |
| Switching off `com.tcl.*` | Yes, if installed | No. Your maker has its own | No |
| Switching off unused Google and Android parts | Yes | Yes | Yes, this is most of the gain |
| Switching off Google's home screen | Yes | Yes | It costs phone casting: [CHROMECAST.md](CHROMECAST.md) |
| Remote button numbers | Similar models | No, find your own | 190 and 191 are reported |
| TCL's `AUTO_START` permission | Yes | No | No |
| The drawing and memory lessons | Yes | Yes | Yes. A faster chip hides mistakes, a smaller memory does not |
| Everything in [TRAPS.md](TRAPS.md) marked **TCL** | Yes | Read it anyway | Skip |

## 1. Decide whether you need it

Often three things give most of the improvement, without a new launcher: switch off unused apps, uninstall streaming apps nobody
opens, and restart the TV. Do [SWITCHING-OFF.md](SWITCHING-OFF.md) first and look again.

You need Android TV 8.0 (SDK 26) or newer for the launcher. It cannot help if the maker blocks installing apps over adb.

### Android versions

The same app runs on all of them, and you need no other build for another version. Three numbers in `launcher/app/build.gradle` look as if they
must match your TV. They need not:

| Number | Meaning | Change it? |
| --- | --- | --- |
| `minSdk 26` | The oldest Android it installs on. The install script asks the TV first | No: older ones lack what the code uses |
| `compileSdk 34` | What it is built with. Your computer needs this SDK platform, whatever the TV runs | Only together with the Gradle plugin |
| `targetSdk 34` | Which of Android's rules it was written for. Newer versions keep those rules for it | Not without testing. 35 and 36 change how windows and the Back button work |

What differs on the TV, which the app looks up by itself:

| From | What changes |
| --- | --- |
| Android 9 | The remote action `sleep` works. Before, it does nothing |
| Android 10 | The Persian font. Before, Android's own |
| Android 14 | "Restart app" opens the App info page, where you choose Force stop: Android no longer lets an app end another one |
| Android 14 | Android no longer says that memory is running low, so Home keeps its pictures until it is itself in the background |

Every change is started on emulators with Android TV 8, 9, 10, 11, 12, 13 and 14 (`tests/emulator-smoke.sh`): Home comes up, takes keys and comes
back from another app. That says nothing about speed, a maker's own changes, casting or a real remote.

## 2. Connect

1. On the TV: Settings → System → About → press OK on "Android TV OS build" seven times. Developer options appear.
2. Switch on **USB debugging** (some TVs say "ADB debugging").
3. Find the address in the network settings, then run:

```bash
tools/tv.py --probe
```

4. Accept the question **on the TV**. It is easily missed: look at the TV, not at the computer.

Newer Google devices refuse port 5555 until you paired once over Wireless debugging: [CHROMECAST.md](CHROMECAST.md#connect).
On a Mac, "No route to host" usually means your terminal app may not use the local network (System Settings → Privacy &
Security → Local Network).

Debugging lets anyone the TV trusts control it. Read [SECURITY.md](../SECURITY.md).

## 3. Write down how the TV is now

Without this you cannot undo with certainty, or show that anything got better. The `backup` folder is ignored by git, because
these files hold serial numbers and account names.

```bash
mkdir -p backup && for c in 'getprop' 'pm list packages -f' 'pm list packages -d' 'settings list system' 'settings list secure' 'settings list global' 'cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME' 'dumpsys meminfo'; do tools/tv.py "$c" > "backup/$(echo "$c" | tr -c 'a-z\n' '_' | cut -c1-40).txt"; done
```

Then answer these. They decide everything that follows:

| Question | Command | Why it matters |
| --- | --- | --- |
| Android version? | `getprop ro.build.version.sdk` | 26 or more. From 30, apps must declare which other apps they can see |
| Exact build? | `getprop ro.build.display.id` | A list for another build may not fit |
| Memory? | `grep -e MemTotal -e MemAvailable /proc/meminfo` | Under 2 GB, be strict about what runs |
| Free storage? | `df -h /data` | Installing and updating need room |
| Screen as apps see it? | `wm size; wm density` | The layout is designed for 1920×1080 at density 320 (960×540 dp) |
| Can phones cast to it? | `tools/cast.py`, on your computer | To compare with later |
| Which app is Home? | `cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME` | That one must be replaced last |
| Which apps could be Home? | the `query-activities` line above | A setup wizard among them is a trap |
| Who owns the Wi-Fi? | `dumpsys wifi \| grep -o 'cname=[^ ]*'` | If it says `setupwraith`, switching that off deletes your Wi-Fi |
| What is already off? | `pm list packages -d` | Leave those out of your list |
| What draws the screen? | `getprop ro.hardware.egl; getprop ro.board.platform` | To compare with others |

## 4. Switch off what you do not need

Follow [SWITCHING-OFF.md](SWITCHING-OFF.md) with your own copy of a list. For now keep the old Home, the setup wizard and the old
screensaver: put a `#` before the lines with `setupwraith`, `dreamx` and `backdrop`. Use the TV for a day. Restart it once.

## 5. Make your own settings

```bash
mkdir -p launcher/personal/res/values && cp devices/tcl-s450g/config.xml launcher/personal/res/values/config.xml
```

For a Chromecast copy `devices/google-chromecast-gtv-4k/config.xml` instead. Git ignores `launcher/personal/`.

Whatever you put there replaces the entry with the same name in `launcher/app/src/main/res/values/config.xml`, where every setting is
explained. A list replaces the **whole** list. The ones most people need:

| Setting | What to enter |
| --- | --- |
| `dock_apps` | Package names for the dock, in order: `pm list packages -3` shows installed apps |
| `live_tv_package`, `hidden_apps` | Your tuner app, or empty |
| `latitude`, `longitude` | For the weather and for sunrise. Two decimals are enough. Empty: no weather |
| `settings_key_scancodes`, `settings_key_keycodes`, `app_keys` | Your remote's buttons, step 9 |
| `shamsi_date`, `lunar_date`, `locale` | Another calendar or language |
| `reduced_motion` | `true` for a very weak graphics chip |

Most other choices (columns, wallpaper, For you, calendars, screensaver time) can be changed on the TV, in Launcher settings.

## 6. Build

```bash
./launcher/gradlew -p launcher --no-daemon testReleaseUnitTest lintRelease assembleRelease
```

The APK is signed with your computer's debug key, `~/.android/debug.keystore`. **Keep a copy of that file.** Android only accepts an
update with the same signature. Without it you must uninstall first, which loses the launcher's settings, and if it is your only Home
you must switch the old one on again before that.

If you want to have this launcher beside CleanYourTV's, or your firmware only allows certain names, build with
`-PlauncherApplicationId=your.name`. The scripts expect `com.gathin.tvhome`; you would then install by hand.

## 7. Install it beside the old Home and look

```bash
STOCK_LAUNCHER=none launcher/build-and-install.sh
```

This installs and opens the new launcher and leaves the old Home in charge. The script then says that Home is not the new launcher and
stops with an error. **Here that is expected.**

Now test with the real remote: every direction, OK, Back, Home, a long OK on an app, opening and leaving three apps, Launcher settings,
sound keys. If the picture is cut off, too large or too small, stop: see [LAUNCHER.md](LAUNCHER.md#another-screen-size).

## 8. Make it the default Home

First, if step 3 showed that `setupwraith` could be Home, read [SWITCHING-OFF.md](SWITCHING-OFF.md#the-setup-wizard), remove the `#` before
its line, and run `tools/disable.sh` with your list again. Then:

```bash
HOME_KEY_SERVICE=1 RESTORE_KEY_SERVICES=1 launcher/build-and-install.sh
```

The script starts the new launcher, checks that it really came up, switches the old one off, sets the new one as Home and checks again. If
that fails it puts the old one back. `HOME_KEY_SERVICE=1` is for remotes whose Home, Settings or app buttons need help; leave
both words out if yours works without.

Check the result yourself. `set-home-activity` can say "Success" and change nothing:

```bash
tools/tv.py 'cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME'
```

Restart the TV and see that the new Home comes up, with Wi-Fi, sound and every remote button. When the new screensaver works too
(next step), do the same for `dreamx` and `backdrop`.

## 9. Permissions and buttons

Give only what you want to use:

| For | Command on the TV |
| --- | --- |
| For you | `pm grant com.gathin.tvhome android.permission.READ_TV_LISTINGS` |
| Now playing | `cmd notification allow_listener com.gathin.tvhome/com.gathin.tvhome.MediaListener 0` |
| "Screensaver starts after" in the settings | `appops set com.gathin.tvhome WRITE_SETTINGS allow` |
| The Wi-Fi name (the script does this one) | `pm grant com.gathin.tvhome android.permission.ACCESS_FINE_LOCATION` |
| The screensaver | `settings put secure screensaver_components com.gathin.tvhome/.ClockDream` |
| **TCL**: let the button helper start (the script does this one) | `cmd appops set com.gathin.tvhome APP_AUTO_START allow; appops write-settings` |

To find a button's number, run `tools/tv.py 'getevent -lt'` and press it. Enter it as `scan:<number>:<package>` in `app_keys`,
in decimal: `getevent` prints hexadecimal. If nothing is printed, the comments in `config.xml` name other ways. Test with the
real remote, never with `input keyevent`.

## 10. Measure and adjust

Use the TV for a day, then follow [MEMORY-AND-SPEED.md](MEMORY-AND-SPEED.md). Change one thing, measure again with the same script, and
keep it only if it helped.

## 11. Finish

Go through [CHECKLIST.md](CHECKLIST.md), then close the door: switch off USB debugging and Wireless debugging and restart.

Updates to system apps switch some of them on again. Home then says so. Check your list, and repair it with `--fix`:

```bash
tools/venv/bin/python -I tools/check.py devices/tcl-s450g/debloat.txt com.gathin.tvhome
```

## Going back

Old Home and everything on the list as it was before:

```bash
tools/restore.sh devices/tcl-s450g/debloat.txt com.google.android.apps.tv.launcherx
```

By hand, if the scripts are not at hand (use your own old Home's name):

```bash
adb shell pm enable --user 0 com.google.android.apps.tv.launcherx
```

If there is no Home at all but adb works, that one command brings it back. If adb does not work either, a factory reset from the
TV's own menu or recovery puts everything back, because nothing was deleted.

## Sharing your result

A folder in `devices/` with a list and a `config.xml`, saying who tried it, on which build and for how long, helps the next person. Leave out
your dock, coordinates, address and names.
