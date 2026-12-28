# lean-android-tv

A fast, quiet Home screen and screensaver for Android TV, and everything we learned while making one slow TV pleasant
to use: what to switch off, how to replace the default launcher, how to save memory, and the traps on the way.

It was built for **one TCL TV with 2 GB of memory**. It is published so that you, or your AI assistant, can adapt it to
another TV, box or stick, such as a Chromecast with Google TV.

![An illustration of the Home screen: a large picture with a title, a row of suggestions, and a dock of apps](docs/home.svg)

*A drawing, not a screenshot.*

## What is in it

- **Home**: a dock with your apps, and one "For you" row with suggestions your own apps already share with the TV.
  You choose which apps may appear. No ads, no account.
- **Screensaver**: a large clock, a new photo from Wikimedia Commons every day, the weather and what is playing.
- **Tools** that switch off apps you do not need, remember how the TV was, and put it back.
- **Guides** for doing the same on another device.

## What has been tried, and what has not

| Device | State |
| --- | --- |
| TCL S450G, Android TV 11, 2 GB | Used every day. Everything in this repository was made and measured on it |
| Chromecast with Google TV 4K and HD, Google TV Streamer | **Not tried by us.** The lists come from CleanYourTV's contributors, who tried them with the original launcher. Our launcher should build for them, but expect to adjust it |
| Any other Android TV, 8.0 or newer | Not tried on a real one; the launcher starts on emulators with Android TV 8 to 14. Start with [PORTING.md](docs/PORTING.md) |

## Start here

| You want to | Read |
| --- | --- |
| Adapt all this to your TV, step by step | [docs/PORTING.md](docs/PORTING.md) |
| Use it on a Chromecast or Google TV Streamer | [docs/CHROMECAST.md](docs/CHROMECAST.md) |
| Switch off apps and services safely | [docs/SWITCHING-OFF.md](docs/SWITCHING-OFF.md) |
| Make a TV faster and save memory | [docs/MEMORY-AND-SPEED.md](docs/MEMORY-AND-SPEED.md) |
| Know what can go wrong first | [docs/TRAPS.md](docs/TRAPS.md) |
| Tick off every check, before and after | [docs/CHECKLIST.md](docs/CHECKLIST.md) |
| Change the launcher or the screensaver | [docs/LAUNCHER.md](docs/LAUNCHER.md), [docs/SCREENSAVER.md](docs/SCREENSAVER.md) |
| Look up an error on another make of TV | [docs/TROUBLESHOOTING.md](docs/TROUBLESHOOTING.md) |
| See what is sent over the network | [SECURITY.md](SECURITY.md) |

## Let an AI assistant do it

Open this folder in Claude Code, Codex or a similar tool on a computer in the same network as the TV, and say:

> Read AGENTS.md, docs/PORTING.md and docs/TRAPS.md. My device is a [make and model]. First only read from it: make a
> backup, tell me what it is, what uses memory and what you suggest. Do not change anything until I say yes, and make
> one kind of change at a time.

## Build it yourself

You need a computer with JDK 17, the Android SDK (platform 34) and Python 3, and a TV with debugging switched on
([how](docs/PORTING.md#2-connect)).

```bash
python3 -m venv tools/venv && tools/venv/bin/pip install -r tools/requirements.txt
```

```bash
mkdir -p launcher/personal/res/values && cp devices/tcl-s450g/config.xml launcher/personal/res/values/
```

```bash
TV_HOST=192.168.1.50 launcher/build-and-install.sh
```

**The last command replaces your Home screen.** Read [PORTING.md](docs/PORTING.md) before you run it. It starts the new
launcher first and only then switches the old one off, and it puts the old one back if something fails.

There is no ready-made APK. You build and sign your own, so you know what is in it and updates install only from you.

## Before you begin

- Everything here is **switched off, never deleted**, so it can be undone. Even so, a wrong choice can leave a TV without a
  Home screen or without Wi-Fi. You do this at your own risk.
- Debugging opens your TV to your home network. Switch it off again when you are done.

## Thanks and licence

The launcher and tools began as [CleanYourTV](https://github.com/Gathin23/cleanyourtv) by Gathin and its contributors.
Go there for many more TVs. The Now Playing part builds on
[CleanXiaomiTV](https://github.com/majnioui/CleanXiaomiTV) and [Cosy TV](https://github.com/samipuro/tv-launcher).
This is a separate project; please do not send them questions about it.

New work here is under the [Apache License 2.0](LICENSE): use it, change it and share it, also commercially, but keep the
notices and say what you changed. The original parts stay under the MIT License. [NOTICE](NOTICE) lists which is which.
