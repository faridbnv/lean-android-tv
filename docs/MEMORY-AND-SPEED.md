# Memory and speed

What made a slow TV feel better, what we measured, and how to measure on yours. All numbers are from one TV: TCL S450G, Android 11,
2 GB, Mali-G31 graphics, 1080p at 60 pictures per second. Yours will differ. The methods should not.

## What helps most

1. **Fewer apps running.** Switch off what nobody uses ([SWITCHING-OFF.md](SWITCHING-OFF.md)) and uninstall streaming apps nobody opens.
2. **A Home that stays small and wakes quickly.** Google's Home, its screensaver and the maker's second Home all take memory.
3. **Not repainting the whole screen.** This was the largest gain in our launcher, see below.
4. **Storage that is not full.** Updates and picture caches need room.

What does not help: "RAM cleaner" apps, closing apps all day, and `am kill-all`. Android keeps old apps in memory on purpose, because
opening them again is then fast, and it frees that memory by itself when it is needed. What hurts is what *runs* or *cannot be freed*.

Changing `swappiness`, zram or the processor's speed needs root. We did not, and this guide does not cover it.

## Measure first

Use the same script before and after, on the same TV, with nothing playing, and run it twice. One number from one run means little.

```bash
TV_HOST=192.168.1.50 tools/venv/bin/python tools/bench.py --keys 36 --series 3
```

It presses keys on the TV, so nobody should be watching. By hand:

| Question | On the TV |
| --- | --- |
| How much is free? | `grep -e MemAvailable -e SwapFree /proc/meminfo` |
| Who uses it? | `dumpsys meminfo \| head -60` |
| How large is Home? | `dumpsys meminfo com.gathin.tvhome \| grep -e TOTAL -e Graphics -e Views -e Activities` |
| Is it smooth? | `dumpsys gfxinfo com.gathin.tvhome reset`, press some keys, then `dumpsys gfxinfo com.gathin.tvhome` |
| Does it work while idle? | `top -b -n 2 -d 10 -m 10` |
| What does an app do in the background? | `dumpsys jobscheduler <package>` |

### Numbers that mislead

- **`Graphics: 0` in `meminfo` can be false.** On our chip, pictures in graphics memory do not appear there, so moving a picture there looks like a
  saving when it is not. Add "Total GPU memory usage" from `gfxinfo` and `IonTotalUsed` from `/proc/meminfo`, if your TV has it.
- **The "Janky frames" percentage cannot compare two builds.** The same build gave 1% and 36% within an hour, with the same keys and the same
  number of pictures. Once one picture waits in the queue, the next ones wait too and all count as late, yet they still arrive 60 times a
  second. Compare "Total frames rendered" and "gpu percentile" for the same keys.
- **Totals of about 38 ms during a fade** were pictures waiting in a queue at a steady 60 per second, not stutter.
- **The first use after an install is always slow.** Android clears the app's compiled drawing programs. For us that cost about 170 ms once.
- **A rebuilt app and an app that ran for two days are not comparable.** Restart both, or wait.
- **A key sent by adb skips part of the real path.** Try the remote too.

## What we found in the launcher

### One flag repainted the whole screen

Moving along the dock was slow, although only one small tile changed. In a parent with
`clipChildren="false"`, Android 11 cannot tell how far a child draws, so it repaints **everything** each time.

The fix: let the containers clip, and give them padding, so that a growing tile and its shadow still fit. On a move
along the dock, the slowest tenth of the pictures took 10 to 12 ms to draw instead of 19 to 20 ms, and the wait for a free buffer fell from
about 12 ms to under 3 ms (`atrace`, one key at a time). At 60 pictures per second there are 16.7 ms for each. Memory fell as well.

To see it on your TV, switch this on, restart the app, and press a key. What flashes is what was repainted. Set it to `false` afterwards.

```bash
tools/tv.py 'setprop debug.hwui.show_dirty_regions true'
```

`setprop log.tag.tvhome.damage DEBUG` makes our launcher write to the log what asked to be redrawn (`DamageLog.java`).

### Other things that counted

| What | Effect |
| --- | --- |
| The dark layers over the large picture are painted into the picture once, not drawn as two extra full-screen layers | Less work for each frame |
| Pictures that are only shown, never changed, live in graphics memory only (`GpuBitmaps.java`) | About 8 MB less at rest, 14 to 28 MB less after browsing |
| A line of text with a shadow is a hardware layer while it grows | No new glyphs and shadows for every size |
| Home says that it covers the whole screen (`setTranslucent(false)`) | The app behind it stops instead of staying alive |
| Home keeps its tiles when Android says "running low" | Coming back to Home: 40 ms instead of 290 to 400 ms |
| The lower picture stays solid while the new one fades in | Two full-screen layers instead of three |
| Pictures are loaded at the size shown, by two workers, with fixed cache sizes | No growth over days |
| Nothing runs on a timer while Home is hidden | About 0.2% of one processor core at rest |

### "Running low" does not mean what it says

`onTrimMemory(TRIM_MEMORY_RUNNING_LOW)` counts how many old apps are still in memory. On a TV with a task killer there are always few, so the
signal comes with 400 to 500 MB free. Our launcher used to throw away its tiles each time and draw them again. Now `MemoryTrimPolicy.java`
looks at the free memory itself and acts below one eighth of the total. **Check that number on your TV.**

### Things we tried that did not work

- The screensaver in its own process: it crashes on Android 11 with a `ClassCastException`.
- Blocking a reporting app's background work instead of switching it off: it started all the same.
- Smaller changes to the glow behind the dock: no difference anyone could measure, so we removed them.

## What it uses now

| | Memory (PSS) |
| --- | --- |
| Home, after two days of normal use | about 53 MB |
| Home, right after a lot of browsing | 63 to 76 MB, plus about 10 MB of graphics cache |
| A streaming app in the background, for comparison | 117 to 134 MB |

Opening one page twelve times in a row raised it from 63 to 73 MB, ever more slowly, with the same number of views: a cache filling, not a leak.

## If your device has less memory

In this order, measuring each time:

1. Switch off more apps. It gives more than any change to the launcher.
2. Launcher settings: 6 suggestions, Advanced effects off, a still wallpaper.
3. `HeroImages.java`: `WIDTH` and `HEIGHT` of the large picture. One picture of 1280×720 is 3.5 MB.
4. The disk caches: 12 MB for large pictures, 16 MB for small ones, 16 MB for the screensaver.
5. For you off entirely.

## How suggestions are renewed

Each app decides when it shares something new. On our TV YouTube did so about every four and a half hours and after waking, others once a
day or only while open. Home sees a change within seconds and cannot ask for one. An app that you switched off, or that a task killer froze,
shares nothing new.

Apps share more than the row shows, so the launcher takes turns with what is there. Come back to Home after ten minutes or more, and what was on
screen goes behind the rest of its app: first what you have not seen, then what you saw longest ago. Within ten minutes the row stays
as you left it. Unfinished titles and pinned ones keep their places. This needs no timer, no internet and no extra reading, so it costs nothing while the
TV is idle. The time is `TURN_MS` in `ShelfTurns.java`. An app that shares only a few titles repeats them sooner: switch on more of its
categories in "Apps in For you".

## For developers

- `atrace gfx view` or Perfetto show whether the main thread, the drawing thread or the graphics chip is late. Ours was always the chip.
- `am profile start --sampling 1000 <process> <file>` works because the manifest has `<profileable android:shell="true"/>`.
- `debug.hwui.overdraw show` colours what is painted several times. Restart the app after setting it, and set it to `false` afterwards.
- Never set an elevation on a direct child of Home's root: its shadow makes the whole screen redraw.
