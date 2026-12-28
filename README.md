<p align="center">
  <img src="docs/foscal-icon.png" width="112" height="112" alt="Foscal app icon" />
</p>

<h1 align="center">Foscal</h1>

Foscal is a calendar app for Android. It shows and edits the calendars that are already on your
phone, keeps local calendars that never leave it, and syncs with Nextcloud, ownCloud, Radicale and
other CalDAV servers through [DAVx⁵](https://www.davx5.com). It has no ads and no tracking, and is
free software under the GPLv3.

<p align="center">
  <img src="docs/screenshot-month.png" width="24%" alt="Month view with the events of the selected day below it" />
  <img src="docs/screenshot-week.png" width="24%" alt="Week view" />
  <img src="docs/screenshot-agenda.png" width="24%" alt="Agenda view" />
  <img src="docs/screenshot-detail.png" width="24%" alt="An event with its time, calendar and place" />
</p>

Foscal is in beta.

## Install

<a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/pxldi/foscal"><img src="https://raw.githubusercontent.com/ImranR98/Obtainium/main/assets/graphics/badge_obtainium.png" alt="Get it on Obtainium" height="54" /></a>

The badge opens [Obtainium](https://obtainium.imranr.dev) with this repository filled in. Obtainium
installs the latest release and tells you about new ones. You can also download the APK from the
[releases page](https://github.com/pxldi/foscal/releases). Foscal needs Android 8.0 or later. It is
not on the Play Store or F-Droid.

## Features

**Views**
- Month, week, three days, day and agenda
- Two home screen widgets: your next events, and a month with event titles
- Drag on the day and week grid to create an event or move one
- Search by title, location and notes

**Events**
- Repeating events, with changes to one occurrence, this and the following ones, or all
- Reminders at the exact minute, with snooze
- Attendees: invite by email, see who accepted, answer invitations
- A Join button for Meet, Zoom, Teams, Webex, Jitsi, Whereby and Nextcloud Talk links
- Quick add understands "Dentist Friday 2-4pm" and "Holiday Oct 19-23", and the same in German

**Calendars**
- Local calendars that work without an account
- Import and export of `.ics` files, including repeating events, time zones and attendees

**Settings**
- Light and dark theme, accent colour or wallpaper colours, 12 or 24 hour clock
- English and German

## Syncing

Foscal reads and writes Android's calendar storage and leaves CalDAV to
[DAVx⁵](https://www.davx5.com), which is free on
[F-Droid](https://f-droid.org/packages/at.bitfire.davdroid). Install DAVx⁵, add your account there,
and its calendars show up in Foscal. Accounts from other sync apps work the same way.

Invitations and replies are written to the calendar. Your server or account sends the emails.

## Permissions and network

| Permission | Used for |
| --- | --- |
| Calendar | Reading and writing events |
| Notifications, exact alarms, start after reboot | Reminders |
| Ignore battery optimisation | Reminders on phones that stop background apps, only if you allow it |
| Location | Showing where you are on the map, only when you ask for it |
| Internet | Map from [OpenFreeMap](https://openfreemap.org) and address search from [Nominatim](https://nominatim.org), only if you turn the map on. Both use OpenStreetMap data |

## Build

You need JDK 17 and the Android SDK with platform 37.1 and build-tools 37.0.0.

```bash
./gradlew :app:assembleDebug     # build
./gradlew :app:installDebug      # install on a connected device
./gradlew :app:lintDebug testDebugUnitTest :core:core-model:test
```

The app is Kotlin and Jetpack Compose, with Hilt and DataStore. The modules:

| Module | Contents |
| --- | --- |
| `app` | Screens, navigation, reminders, widget |
| `core/core-model` | Events, recurrence, `.ics` and quick add, in plain Kotlin |
| `core/core-data` | Android calendar storage and settings |
| `core/core-ui` | Theme, fonts, shared components |
| `benchmark` | Records the baseline profile |

Bug reports and pull requests are welcome. [AGENTS.md](AGENTS.md) holds the design rules and the
known traps in the code. Commit subjects follow
[Conventional Commits](https://www.conventionalcommits.org), because the release notes are built
from them.

### Baseline profile

Release builds ship a baseline profile: a list of the classes and methods the app runs on the way
to a usable calendar, which ART compiles ahead of time at install. Without it every one of those
methods is interpreted and JIT-compiled during someone's first few sessions, which is why a fresh
install can feel janky on a phone that is otherwise fine.

The profile is generated on a device and **committed**, so ordinary release builds — CI included —
never need one. Regenerate it when the startup path or the paging code changes meaningfully.

It needs a device where ART will hand back its profile, which means `ro.debuggable=1`: an emulator
running an **AOSP or `google_apis`** image, *not* a `google_apis_playstore` one, or a rooted phone.

```bash
sdkmanager "system-images;android-34;aosp_atd;x86_64"
avdmanager create avd -n foscal-baseline -k "system-images;android-34;aosp_atd;x86_64"
emulator -avd foscal-baseline -no-window -no-audio &
adb wait-for-device && adb shell getprop ro.debuggable   # must print 1

./gradlew :app:generateReleaseBaselineProfile
```

The run installs an unminified release build, walks it through onboarding and a few page turns, and
writes the result to `app/src/release/generated/baselineProfiles/`. Commit what lands there.

Give the device a phone-shaped screen before running. Some test images default to something far
smaller — an `aosp_atd` image here reported 320x640 — and a profile recorded on a screen nothing
like a phone is a profile of the wrong app:

```bash
adb shell wm size 1080x2400 && adb shell wm density 420
```

Afterwards, check the profile actually covers the calendar rather than just the way in:

```bash
grep -o 'app/foscal/ui/[a-z]*' app/src/release/generated/baselineProfiles/baseline-prof.txt \
  | sort | uniq -c | sort -rn
```

If `onboarding` dominates and `month` / `week` / `agenda` have only a handful of rules each, the
journey never reached the calendar and the profile is not worth committing.

Expect it to take a while — it builds the app twice and runs the journey several times over. The
journey itself lives in `benchmark/`, which is a test-only module and is never part of the APK.

## License

Copyright (C) the Foscal authors.

This program is free software: you can redistribute it and/or modify it under
the terms of the GNU General Public License as published by the Free Software
Foundation, either version 3 of the License, or (at your option) any later
version. See [LICENSE](LICENSE) for the full text.
