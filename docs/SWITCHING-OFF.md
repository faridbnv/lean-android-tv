# Switching off what you do not need

"Off" here means `pm disable-user --user 0 <package>`: the app stays on the TV but cannot run, and `pm enable` brings it back. Never
uninstall system apps: getting one back can need a factory reset.

## The method

1. Make the backup from [PORTING.md](PORTING.md#3-write-down-how-the-tv-is-now).
2. Copy the nearest list from `devices/`, and remove every line that is not on your TV or that you want to keep.
3. Apply it. The tool first writes down how things were, so `restore.sh` can undo exactly that:

```bash
tools/disable.sh devices/tcl-s450g/debloat.txt
```

4. Use the TV: every streaming app, sound, inputs, voice, casting, the remote's buttons. Then restart it and look again.

The tool stops you from switching off known core parts, the Wi-Fi's owner and the inputs' owner. Do not override it to get further;
find out why it stopped.

The record is kept in the folder `.cleanyourtv` in your home folder on the computer, one per TV and list.

What this gives: fewer things running after a start, less memory in use, fewer messages, fewer reports sent. It does not
remove ads inside the streaming apps, and it does not make a slow chip fast.

## Which ones

### On any Google TV or Android TV

Reported as safe by several people. Check each name on your TV: `pm list packages | grep <name>`.

| Package | What it is | You lose |
| --- | --- | --- |
| `com.google.android.feedback`, `com.android.tv.feedbackconsent` | Feedback forms | Nothing |
| `com.google.android.tv.remotecontrol.logging` | Reports on use of the remote | Nothing |
| `com.google.android.apps.tv.netoscope` | Network reports | Nothing |
| `com.google.android.adservices.api`, `com.google.android.ext.adservices.api` | Google's advertising services | Nothing seen. Switch on again if the Play Store misbehaves |
| `com.google.android.federatedcompute`, `com.google.android.ondevicepersonalization.services` | Personalisation | As above |
| `android.autoinstalls.config.google.gtvpai` | A list of apps to install during setup | Nothing after setup |
| `com.google.android.play.games` | Play Games | Its saved games |
| `com.google.android.videos` | Google's films | Films you bought there. It also feeds suggestions to Home |
| `com.android.printspooler` | Printing | Printing |
| `com.google.android.marvin.talkback` | The screen reader | **Ask first. Someone may need it** |
| `com.google.android.apps.tv.dreamx`, `com.google.android.backdrop` | Google's screensaver | The screensaver, until you choose another ([SCREENSAVER.md](SCREENSAVER.md)) |

On the TCL we switched off only the setup list, `dreamx`, the setup wizard and the old Home from this group. The rest was not installed
there, or we did not try it.

### Only TCL

See [devices/tcl-s450g/debloat.txt](../devices/tcl-s450g/debloat.txt). We left TCL's task killer `com.tcl.guard` on although many lists switch it
off: part of it runs inside Android's system process. We also left its updater on, because it carries firmware updates.

Your maker has its own: look for its name with `pm list packages -s | grep -i <maker>`, and search
[CleanYourTV's lists](https://github.com/Gathin23/cleanyourtv/tree/fa1a2f00f2b7b12c83b3bc539d91f32f4b1d4dd8/examples) for your model.
`tools/venv/bin/python -I tools/privacy.py` lists likely reporting apps and says how it knows.

### Ask the owner

Streaming apps, Google Assistant (`com.google.android.katniss`), casting (`com.google.android.apps.mediashell`), the phone remote
(`com.google.android.tv.remote.service`), Alexa, the maker's account, the maker's updater.

### Never

The TV may not start again:

- `android`, `com.android.systemui`, `com.android.settings`, `com.android.tv.settings`, `com.android.shell`, `com.android.phone`
- anything with `permissioncontroller`, `packageinstaller`, `ext.services`, `ext.shared`, `modulemetadata`, `overlay`
- `com.android.providers.*`, except perhaps calendar, contacts, user dictionary and blocked numbers
- Play Services (`com.google.android.gms`) and the services framework (`com.google.android.gsf`), if you use any Google app
- the maker's tuner, input, picture and sound services, for example `com.mediatek.*` and `com.cltv.mal`
- Bluetooth, and services that update the remote, such as `dfuservice`
- an app you cannot name. Leave it on and look it up

Never open "factory", "test" or "engineering" apps. Some of them change panel settings that cannot be read back.

## The setup wizard

`com.google.android.tungsten.setupwraith` ran when the TV was new. It can also be Home, with a higher rank than an app you installed. If you
switch off Google's home screen and leave the wizard on, it may take over Home and, on Google TV 14, crash again and again. So with
a new launcher it usually has to go too. Two things to know first:

1. **It may own your Wi-Fi.** Android deletes a switched-off app's saved networks. Check with
   `dumpsys wifi | grep -o 'cname=[^ ]*'`. If the wizard is named, open the TV's network settings, forget the network, join it again and
   check once more. `disable.sh` leaves the wizard on while it owns a network.
2. **On Google's own devices it holds the keys for casting.** Without it, phones say "Untrusted device" after the next restart. See
   [CHROMECAST.md](CHROMECAST.md#casting-or-your-own-home).

On our TCL it is off and nothing was lost: its Cast receiver still signs. Ask yours with `tools/cast.py`, before and after a restart.

## The default launcher

Order matters: install the new one, open it, test it, and only then switch off the old one.
[PORTING.md, steps 7 and 8](PORTING.md#7-install-it-beside-the-old-home-and-look) do that. Never put the old Home into a list that you apply
before the new one works.

What you lose with Google's home screen (`com.google.android.apps.tv.launcherx`): its suggestions across services, profiles, its quick
settings panel, and some app buttons on the remote, which `app_keys` can bring back.

## They come back

An update to a system app switches it on again. On our TV that happened twice in three weeks. We tried to prevent it: blocking its background
work and its automatic start both had no effect. So:

- Home says "… is on again" when it sees one.
- `tools/check.py <list> com.gathin.tvhome` compares the TV with your list, and `--fix` switches them off again. It needs
  adb, so do it when you have debugging on anyway.
- A firmware update can bring back everything, the old Home too. Run the check after each one.

## Undo

Everything on the list: `tools/restore.sh <the same list> <old launcher>`. One app: `tools/tv.py 'pm enable --user 0 <package>'`.
