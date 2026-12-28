# The launcher

A plain Java Android app, about 700 KB when built, with two small AndroidX libraries (RecyclerView and DynamicAnimation). It needs Android 8.0
(SDK 26) or newer. It began as CleanYourTV 3.1.

## What the owner sees

- **Dock**: the apps you chose, at the bottom. Hold OK on one for Replace, Move, App info and Restart app (from Android 14 it opens App info, where you choose Force stop). Down shows all other apps.
- **For you**: one row above the dock, 6 suggestions unless you choose more. The one in focus fills the screen with its picture, title, source, and time
  left if you did not finish it. Hold OK to pin or hide one.
- **Apps in For you**: the icon with three sliders above the row. Each app that shares suggestions is listed, and **new ones start switched
  off**. "Show some" and "Show more" decide its share. Single categories can be switched off.
- **Time and panel**: at the top right. The panel has the player's buttons, Launcher settings, inputs, Wi-Fi and TV settings.
- **Edit mode**: everything amber, with a Done button, so nobody edits by accident.
- **Two messages**: "… is on again" when an app you switched off is back, and a hint how to restart an app that you left twice within
  seconds.
- **Date and calendars**: in Launcher settings. The Gregorian and the Persian calendar, for Home and the screensaver apart.
- **Screensaver**: hold Back for one second. See [SCREENSAVER.md](SCREENSAVER.md).

## Where suggestions come from

Android has a shared place, `TvProvider`, where apps publish rows and "Continue watching". The launcher only reads that. It uses no
account, reads no other app's data and looks at no screen. So an app that publishes nothing cannot appear, and **the
launcher cannot improve what an app publishes**. Netflix, for instance, may share nothing with other launchers.

To see what your apps share:

```bash
tools/tv.py 'content query --uri content://android.media.tv/preview_program --projection package_name:title | head -20'
```

This prints what is recommended in this household. Do not share it. Some TVs, ours too, answer "No result found" although there are
suggestions: the shell may not read them there. The page "Apps in For you" shows which apps share something.

## Where things are

| To change | Class |
| --- | --- |
| Start, focus, opening apps, inputs | `MainActivity` (large; read only the part you need) |
| Tiles, dock, saved order | `AppAdapter`, `Order`, `EditStage` |
| Positions and sizes | `HomeGeometry` |
| The row and the large picture | `ForYouShelf`, `ForYouHero`, `HeroImages`, `HeroScrim` |
| Which suggestions, in what order | `ShelfReader` (reads), `SourceCatalog` (who shares what), `ShelfPicker` (chooses), `ShelfTurns` (whose turn it is) |
| The page of apps | `ShelfSourcesDialog` |
| Panel and capsule | `ControlPanel`, `PanelFocus`, `Capsule` |
| What is playing | `NowPlaying`, `NowPlayingPanel`, `MediaListener` |
| Settings pages | `LauncherSettingsActivity`, `SettingsSheet`, `HomeChoices`, `DatePreview` |
| The remote's buttons | `HomeKeyService`, `InputKeyService`, `RemoteKeys`, `ServiceRepair` |
| Memory | `MemoryTrimPolicy`, `GpuBitmaps`, `CacheFiles` |
| All connections | `SafeHttps`: use nothing else |
| Settings from files | `Config` |

Rules that can be tested without a TV are in small classes without Android parts (`ShelfPicker`, `HomeGeometry`, `MemoryTrimPolicy`, …), each with a
test. Keep new rules like that.

## Settings: three places

1. `launcher/app/src/main/res/values/config.xml`: the defaults, with an explanation of each.
2. `launcher/personal/res/values/config.xml`: yours. Replaces entries of 1 when you build. Not in git.
3. A `config.json` on the TV, sent with `tools/theme.sh <folder>`: changes many settings without a new build. The keys are described in
   [CleanYourTV's themes](https://github.com/Gathin23/cleanyourtv/blob/fa1a2f00f2b7b12c83b3bc539d91f32f4b1d4dd8/themes/README.md); keys added there later are not known here.

What is changed on the TV in Launcher settings wins over all three.

A text or picture can be replaced the same way: put a resource with the same name in `launcher/personal/res`.

## Another screen size

Home is designed for 960×540 dp: 1920×1080 at density 320, which is what most TVs report, 4K ones too. The numbers in `HomeGeometry` are
fixed for that size. If `wm size` and `wm density` give something else (width × 160 ÷ density is not 960):

- The dock and the row will not fill the screen, or will be cut off.
- Either scale the constants in `HomeGeometry` by the real width, or test with `wm density` set to match, and put it back
  with `wm density reset`. That changes all apps, so it is for testing only.
- `HomeGeometryTest` shows what must stay true: the row never touches the dock.

## Adjusting it to a device

- **No inputs** (stick, box): `live_tv_package` empty, `show_inputs_pill` false.
- **Weak graphics**: `reduced_motion` true. Leave `advanced_effects` off.
- **Another language**: texts we added are English only so far (`np_*` and `edit_*` in `now_playing.xml`, and others in
  `strings.xml`). The older ones exist in many languages.
- **The remote**: see step 9 in [PORTING.md](PORTING.md#9-permissions-and-buttons).
- **Other Android versions**: used every day on 11, only started on emulators for the others. See [PORTING.md](PORTING.md#android-versions). Look first
  at button services, starting apps from them, and the screensaver.

## Known limits

- Tried on one TV. Screens of other sizes and right-to-left languages have had little testing.
- An app may still show its own profile page before it plays what you chose.
- The sound level is the TV's own business; the launcher leaves the sound keys alone unless you set `consume_volume_keys`.
- The launcher can say that a switched-off app is back, but only adb can switch it off.
