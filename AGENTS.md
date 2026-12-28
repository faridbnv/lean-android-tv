# For AI assistants (Claude, Codex and others)

You are probably here to adapt this to someone's TV. It was made for one TCL (Android TV 11, 2 GB). Treat everything
that names TCL as an example, and everything about Chromecast as somebody else's report.

## Read in this order

1. [docs/PORTING.md](docs/PORTING.md): the steps, and which parts apply to which kind of device
2. [docs/TRAPS.md](docs/TRAPS.md): what went wrong for us, so that it does not for you
3. [docs/CHROMECAST.md](docs/CHROMECAST.md) if it is a Google device
4. The guide for the part you are changing. [docs/CHECKLIST.md](docs/CHECKLIST.md) before you say it is done

## Rules for the TV

- **Read first, change later.** Make the backup in PORTING.md, report what you found, and wait for a yes.
- **Someone may be watching.** Before you install anything or send a key, look at what is in front:
  `dumpsys activity activities | grep mResumedActivity`. If it is not Home or the screensaver, ask.
- **Switch off, never uninstall**: `pm disable-user --user 0 <package>`, one package per command, in small groups. Let the
  owner use the TV between groups.
- **Never switch off** what SWITCHING-OFF.md lists as core. The TV may not start again.
- **Never switch off the old Home before the new one has been seen working.** Test with the real remote: a key sent by adb
  proves nothing about it.
- Ask the owner about streaming apps, voice search, casting, the screen reader and the updater. You cannot know.
- Never enter passwords, change accounts, flash firmware or root the TV.
- Say what you did not test. "It built" is not "it works on the TV".

## Rules for this repository

- **Nothing personal goes into git.** Dock, coordinates and remote buttons go in `launcher/personal/` (ignored by git).
  No IP or MAC addresses, Wi-Fi names, serial numbers, account names, screenshots, `dumpsys` output, keys or APKs. Examples use
  `192.168.1.50`. Read [SECURITY.md](SECURITY.md).
- Keep the notices in [NOTICE](NOTICE) and `licenses/`.
- Plain Java, no Kotlin, no new libraries without a strong reason: the APK is about 700 KB and should stay small.
- Anything you claim about speed or memory needs a measurement before and after, with the same script
  ([docs/MEMORY-AND-SPEED.md](docs/MEMORY-AND-SPEED.md)).
- A new device gets a folder in `devices/` with `debloat.txt` and `config.xml`. Say at the top who tried it and on which build.

## Map

| Path | What |
| --- | --- |
| `launcher/` | The Android app: Home and screensaver, package `com.gathin.tvhome` |
| `launcher/app/src/main/res/values/config.xml` | Every setting, explained in comments |
| `launcher/personal/res/` | Your own values, which replace the ones above. Not in git |
| `launcher/build-and-install.sh` | Builds, installs, takes over Home, undoes it on failure |
| `devices/` | A list of apps to switch off and a settings file, per device |
| `tools/tv.py` | Runs a shell command on the TV |
| `tools/disable.sh`, `restore.sh`, `check.py` | Switch off a list, undo it, find what came back |
| `tools/cast.py` | Asks whether phones can cast to the TV; `--repair` for Google's own devices |
| `tools/privacy.py`, `bench.py`, `adb-closed.py` | Lists reporting apps, measures Home, checks that debugging is closed |
| `tests/` | Tests of the tools and of the links in the guides. `emulator-smoke.sh` is for emulators only, never a real TV |

`docs/LAUNCHER.md` says which class does what.

Comments that name `examples/…`, `themes/…`, `addons/…`, `docs/devices/…` or a number like #123 mean
[CleanYourTV at the commit this began from](https://github.com/Gathin23/cleanyourtv/tree/fa1a2f00f2b7b12c83b3bc539d91f32f4b1d4dd8).

## Build and test

JDK 17 and Android SDK platform 34. Set `ANDROID_HOME`, or write `sdk.dir=…` in `launcher/local.properties`.

```bash
./launcher/gradlew -p launcher --no-daemon testReleaseUnitTest lintRelease assembleRelease
```

```bash
tools/venv/bin/python -m unittest discover -s tests
```

Neither needs a TV.
