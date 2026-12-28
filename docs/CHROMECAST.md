# Chromecast with Google TV and Google TV Streamer

**We have none of these devices.** The facts below were reported by CleanYourTV's contributors, on the builds named here, with the original
launcher. What we add are the consequences for this version, and those are not tested. If you try it, please report back.

| | Chromecast 4K | Chromecast HD | Google TV Streamer |
| --- | --- | --- | --- |
| Code name | `sabrina` | `boreal` | `kirkwood` |
| Memory | 2 GB | **1.4 GB**, about 480 MB free at rest | 4 GB |
| Storage | | 4.3 GB, 82% full when new | |
| Build in the report | Google TV 14, `UTTC.250917.004` | the same | Google TV 14, `UTTK.260317.003` |
| Lists | [all](../devices/google-chromecast-gtv-4k/debloat.txt), [keep casting](../devices/google-chromecast-gtv-4k/debloat-keep-cast.txt) | [all](../devices/google-chromecast-gtv-hd/debloat.txt) | [all](../devices/google-tv-streamer-4k-kirkwood/debloat.txt) |

Read the top of your device's list: it has many more details than this page.

## What is different from our TCL

- No tuner, no HDMI inputs, no maker's apps. The TCL list is of no use here. The Google and Android parts are.
- Android 14 instead of 11, with stricter rules about what may start in the background.
- Wi-Fi is often the only connection, so losing it also means losing adb.
- Google's own home screen, setup wizard and casting are tied together.

## Connect

Port 5555 is closed until you paired once with Google's `adb`:

1. Developer options → **Wireless debugging** → Pair device with pairing code. Keep that page open.
2. Use the address and port shown there:

```bash
adb pair 192.168.1.50:37000
```

3. Use the port on the main Wireless debugging page, which is a different one:

```bash
adb connect 192.168.1.50:41000
```

```bash
adb tcpip 5555
```

After that `tools/tv.py` works. The TV asks once more, because the tool has a key of its own. Port 5555 closes at every restart, and Wireless debugging switches itself off too: switch it on again,
connect, and repeat `adb tcpip 5555`. The address can change after a restart; `adb mdns services` shows it. With an Ethernet
adapter, Wireless debugging may refuse to stay on: unplug it while pairing.

## Casting, or your own Home

Decide this first, because you may not get both without extra work.

The setup wizard (`com.google.android.tungsten.setupwraith`) holds the credentials casting needs. A new Home needs the wizard off, because
otherwise the wizard takes Home. After the next restart, phones then say "Untrusted device".

| Choice | You get | You lose |
| --- | --- | --- |
| **A. Only switch things off** ([keep-casting list](../devices/google-chromecast-gtv-4k/debloat-keep-cast.txt)) | Less running, casting works, least risk | Google's Home stays |
| **B. New Home, no phone casting** (full list) | The new launcher everywhere | Casting from phones, after a restart |
| **C. New Home and an app that repairs casting at each start** | Both, according to one report on the HD, with [Cast Fix](https://github.com/thayford/castfix) | One more app, which uses the device's own adb. Read its code first; we have not |
| **D. New Home by redirect**: Google's Home stays on, `stock_home_redirect` sends you to the new one | Casting, and the new Home when you press Home | After a restart Google's Home shows until you press Home. Both launchers use memory |

**We suggest A first.** Live with it for some days. It may be all you need, mostly on the HD.

The launcher itself does nothing to casting. What matters is whether the Cast receiver still has its credentials. Ask it, before and after,
and always after a restart too:

```bash
tools/cast.py
```

It needs no adb and changes nothing. With **B** you can bring casting back by hand after each restart of the device:

```bash
tools/cast.py --repair
```

That switches the wizard on for a moment, restarts the receiver, waits until it can sign, and switches the wizard off again. It is the way
the contributors described, made into one command. **We have tried it only against a pretend TV**, not on a Google device.

For D, put this in your `config.xml`, install with `STOCK_LAUNCHER=none` and `HOME_KEY_SERVICE=1`. The script then stops at its Home
check before it reaches the button helper, so switch that on by hand as the comments in `HomeKeyService.java` show:

```xml
<string name="stock_home_redirect" translatable="false">com.google.android.apps.tv.launcherx</string>
```

## Before you switch off the setup wizard

It may own your Wi-Fi network, and Android deletes a network together with its owner. **On a stick that cuts off adb as well.**

1. `tools/tv.py "dumpsys wifi | grep -o 'cname=[^ ]*'"`
2. If any line names `setupwraith`: Settings → Network & Internet → your network → Forget. Join it again there.
3. Repeat 1 until every line says `android.uid.system`.

Know how to reset the device with its button before you start.

## Settings to begin with

[devices/google-chromecast-gtv-4k/config.xml](../devices/google-chromecast-gtv-4k/config.xml) leaves out Live TV and inputs, and maps the YouTube (190) and
Netflix (191) buttons. The YouTube button does nothing once Google's Home is off; Netflix still worked on the HD, not on the
Streamer. On the Streamer, both button helpers were reported to stop the sound keys from repeating while held. If you notice that, set `key_filter` to `false`; the mapped buttons then stop working.

Then follow [PORTING.md](PORTING.md).

## Optimising the launcher for these devices

Nothing here is measured. It is where we would look first, in this order.

1. **Does it look right?** `wm size` and `wm density` should say 1920×1080 and 320. A 4K interface needs a check of
   [the layout](LAUNCHER.md#another-screen-size).
2. **HD, 1.4 GB.** Keep the row at 6 suggestions, leave Advanced effects off, and measure while a film plays: does the film's app
   survive when you go Home and back? If not, lower the picture size in `HeroImages` (`WIDTH`, `HEIGHT`) and the cache sizes before you
   remove features.
3. **Does Home drop its tiles too early or too late?** `MemoryTrimPolicy` waits until less than an eighth of the memory is free. That number was
   chosen for a TCL whose own task killer acts at 240 MB. Watch it on yours.
4. **Smoothness.** Measure before you change anything ([MEMORY-AND-SPEED.md](MEMORY-AND-SPEED.md)). These chips may not need our tricks. Android's
   animations were already at half length on this build.
5. **Android 14.** What is different there is in [PORTING.md](PORTING.md#android-versions). Test especially: starting apps with the remote's
   buttons, the screensaver starting and ending, Now playing, and the button helper after a restart.
6. **Screensaver.** After `dreamx` is off, choose the new one with the command in [SCREENSAVER.md](SCREENSAVER.md). On an OLED TV read
   its note on burn-in: a stick can be connected to any kind of screen.

## What to test afterwards

`tools/cast.py`, then casting from a phone and from a tablet, both after a restart too. The Assistant button. The sound and power buttons for the TV. YouTube and Netflix
buttons. Typing with the on-screen keyboard. Wi-Fi after pulling out the power plug. Then the whole [CHECKLIST.md](CHECKLIST.md).
