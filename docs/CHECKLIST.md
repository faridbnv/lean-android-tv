# Checklist

Copy it, and tick with the owner of the TV beside you.

## Before you change anything

- [ ] The owner knows what will change and what might be lost: suggestions of Google's Home, profiles, casting on Google devices
- [ ] Nobody is watching
- [ ] Backup made ([how](PORTING.md#3-write-down-how-the-tv-is-now)), and it is not empty
- [ ] `tools/cast.py` run once, if casting is used
- [ ] Android version, exact build, memory and free storage written down
- [ ] You know who is Home, who else could be, and who owns the Wi-Fi
- [ ] You know how to restart and reset the device without its Home screen
- [ ] Measured once: free memory, and how long opening and leaving an app takes

## After switching apps off

- [ ] Restarted once
- [ ] Wi-Fi or Ethernet connected
- [ ] Every streaming app starts and plays, with sound
- [ ] The remote: arrows, OK, Back, Home, sound, mute, power, voice, app buttons
- [ ] HDMI inputs, tuner and sound bar, if there are any
- [ ] Casting, if it is used: `tools/cast.py` says that the receiver signs, and a phone plays something. Both after a restart too
- [ ] On-screen keyboard
- [ ] Play Store opens
- [ ] `pm list packages -d` shows what you meant, and nothing else

## After installing the launcher

- [ ] `resolve-activity` names `com.gathin.tvhome` as Home, after a restart too
- [ ] Home button works from inside every app, with the real remote
- [ ] Nothing is cut off at the edges, and text is readable from the sofa
- [ ] Moving along the dock and the row is smooth
- [ ] Hold OK on a tile: the menu opens, and Move works
- [ ] For you shows only apps that were chosen, and its cards open the right title
- [ ] Now playing shows and controls a song
- [ ] Settings, inputs and Wi-Fi open from the panel
- [ ] The dock is still in the same order after a restart

## The screensaver

- [ ] It starts after the time you set, and any button ends it
- [ ] Back held for one second starts it, from Home and from inside an app. A short Back still goes back
- [ ] It does **not** start during a film
- [ ] The right time, date and weather, or no weather
- [ ] The photo's title and author are shown
- [ ] OLED: you read [the warning](SCREENSAVER.md#oled-screens)

## After some days

- [ ] Measured again with the same script. Home's memory has not kept growing
- [ ] `check.py` finds nothing that came back
- [ ] No app closes more often than before
- [ ] The owner likes it better. If not, [go back](PORTING.md#going-back)

## When you finish

- [ ] USB debugging off, Wireless debugging off, TV restarted
- [ ] `python3 tools/adb-closed.py <address>` says closed
- [ ] `debug.*` and `log.tag.*` properties you set are back (a restart does that)
- [ ] Files you put on the TV are gone: `/data/local/tmp`, `/sdcard`, `resume-probe.json`
- [ ] Screenshots and dumps are deleted or safe
- [ ] Your signing key and your `launcher/personal` folder are backed up, not in git

## Before you publish anything

- [ ] `git status --ignored` shows your personal files as ignored
- [ ] Searched files **and history** for: your name, e-mail, computer's name, `/Users/`, `/home/`, `192.168.`, `10.`, MAC addresses, Wi-Fi name,
      serial number, city, coordinates, time zone, app names, titles of what you watch
- [ ] Looked at every picture, and at its hidden data
- [ ] No APK, keystore, `adbkey` or `local.properties`
- [ ] `git log --format=fuller` shows only what you want to be known
- [ ] All notices of others are still there
