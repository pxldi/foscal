# Changelog

What changed for users in each release. Generated from the commit history with
[git-cliff](https://git-cliff.org); regenerate it with `git cliff -o CHANGELOG.md`.

## 0.19.0 (2026-12-28)

### Features

- **widget:** Add a month widget with event titles (473b717)

### Fixes

- **nav:** Let the page follow the finger on the back gesture (6b1b101)

## 0.18.0 (2026-12-28)

### Features

- **theme:** Give the app a plainer look and a new typeface (45c3b6b)
- **quick-add:** Read dates and time ranges in English (4d2ba18)
- **map:** Draw the map in the app's own style, light and dark (188b911)

### Fixes

- **views:** Give every view a way out when no calendar is shown (#6) (a33fca1)
- **home:** Open the view sheet whole when it is only just over half the screen (#7) (09898c7)
- **series:** Keep the other occurrences intact when one of a series changes (#11) (2cba777)
- **views:** Draw events past midnight on both days and show untitled ones (#12) (4497b00)
- **theme:** Make settings cards, custom accents and large text readable (#13) (7ec8514)
- **maps:** Credit OpenStreetMap and write coordinates with a decimal point (1fcd7fd)
- **search:** Keep the place in the results after opening an event (587cfcc)
- **month:** Stop showing "No events" while the calendar is still being read (03c5338)
- **onboarding:** Keep running when no app can open the DAVx⁵ page (87f77d9)
- **quickadd:** Start at the top with the keyboard open (0dc61c0)
- **month:** Show the day list beside the grid in landscape (ee6dda7)
- **reminders:** Deliver reminders that came due while the phone was off (d0102e9)
- **views:** Follow a time zone change without a restart (a19434a)
- **month:** Turn the page when a day of the next or previous month is tapped (5a82422)
- **editor:** Save events without a title and mark the chosen repeat for TalkBack (73f268a)
- **map:** Ask for the location only on request, tell a failed search from no match and add a dark map (7e1c9a0)
- **ics:** Export visibility, availability, status, colour and extra dates (2a3a21d)
- **widget:** Reload the events with the date and keep all-day events for the whole day (4cbc7a4)
- **home:** Open in the last used or chosen view (43ca2e0)

### Performance

- **views:** Read the calendar a few times during a sync instead of once per change (11eba06)

## 0.17.0 (2026-10-02)

### Features

- **onboarding:** Animate the mark, the waits and the theme choice (08026fc)
- **quickadd:** Understand German phrases (#3) (eca26cf)
- **a11y:** Move events without dragging, and make TalkBack read the calendar (#1) (febd3d7)

### Fixes

- **onboarding:** Keep the preview in step with the theme and apart from today (b9b9495)
- **onboarding:** Give the splash the app's own background (03a2e56)
- **onboarding:** Show each wait in full after its step has arrived (b1c8d1d)
- **maps:** Point the Nominatim User-Agent at pxldi/foscal (97f107e)

## 0.16.0 (2026-10-02)

### Features

- Translate Foscal into German (9168f05)

### Fixes

- **calendars:** Follow the phone's show and sync settings for calendars (513972a)
- **timeline:** Count columns per overlapping run, not per day (ce002ce)
- Write dates in the order the language writes them (31529fb)
- Align two German labels with the rest of the translation (79e798c)
- **settings:** Clearer German for wallpaper colours and reminder warnings (8a9654f)

## 0.15.0 (2026-09-24)

### Features

- **event:** Report refused writes and offer Undo on delete (e0b6559)
- **onboarding:** Offer app settings once calendar access is denied for good (5341e5f)
- **event:** Describe the whole repeat rule on the event detail screen (eb4d55b)

### Fixes

- **reminders:** Aim snoozed reminders at the reminder receiver (d6ed3e2)
- **quick-add:** Stop quick add crashing on an impossible time (60c4c1f)
- **recurrence:** Keep past occurrences where they were on a this-and-following split (07e66eb)
- **reminders:** Run syncNow as plain work below API 31 (d961fe4)
- **reminders:** Re-arm reminders when a calendar is hidden or shown (9faa27a)
- **reminders:** Re-arm reminders when exact alarms are granted (1ff9264)
- **reminders:** Keep reminder syncs from disarming or orphaning alarms (2b0e671)
- **ics:** Read other apps' .ics files as those apps show them (2ee810e)
- **ics:** Import .ics files once, and without exception rows on synced calendars (61e4863)
- **ics:** Export cancelled occurrences stored in the EXDATE column (199163b)
- **ics:** Export timed events with TZID and a generated VTIMEZONE (fbab460)
- **quick-add:** Read a bare quick-add time as afternoon on the 12-hour clock (2ebc4ce)
- **quick-add:** Keep quick add's Add event button above the keyboard (815bf25)
- **recurrence:** Count edited, cancelled and EXDATE occurrences when rebasing a split COUNT (99849e7)
- **editor:** Keep editor drafts through Back, process death and a moved start (f30fcf1)
- **onboarding:** Explain a final notification denial instead of opening settings (6e99325)
- **calendars:** Keep read-only calendars out of every write path (e6e090f)
- **timeline:** Repair the gutter, weekend tint, titles and the new-event date (b0f93f7)
- **reminders:** Check vendor autostart screens with the package manager (dfb755d)
- Route the launch intent only on a fresh start (9d9a847)
- **ui:** Style the system bars from the app's own theme (07696ea)
- **ics:** Stop claiming http and https .ics links (ef6f8c7)
- **maps:** Point the Nominatim User-Agent at the real repository (eb951c4)
- **reminders:** Make the reminder notification's tap intent immutable (120d8ee)
- **reminders:** Drop the QUICKBOOT actions from the exported system receiver (79f1a8d)
- **ics:** Count exported events the way the export picker counts them (815b615)
- **search:** Show "No matching events" only after a search has come back empty (bc653a4)
- **ui:** Mount the feedback snackbar on detail, settings and location screens (4b7088a)
- **event:** Keep every pending delete undoable until it is written (a4d1638)
- **onboarding:** Keep the onboarding step through rotation (4f99acc)

## 0.14.0 (2026-08-20)

### Features

- Make replies land, fold the attendee list, and make the grid felt; release 0.14.0 (#25) (cc852da)

## 0.13.0 (2026-08-19)

### Features

- Make the week grid readable, add guests, event colours and a new icon; release 0.13.0 (#24) (780df3f)

## 0.12.0 (2026-08-18)

### Features

- Let other apps open Foscal, and manage calendars; release 0.12.0 (#23) (9a60fdb)

## 0.11.0 (2026-08-18)

### Features

- Give Foscal a new mark, let Settings add calendars, and render HTML notes; release 0.11.0 (#22) (78195b3)

## 0.10.1 (2026-08-18)

### Features

- **widget:** Drop the month widget (3d04b23)
- **widget:** Rebuild the agenda widget around the date (d55410b)

### Fixes

- **agenda:** Land the agenda on today in one movement (79745e2)
- **ui:** Hold the calendar still from the destination that actually owns the transition (9c7c9bd)
- **settings:** Make Settings somewhere you navigate to, so back can come back (77c4d44)

## 0.10.0 (2026-08-18)

### Features

- **settings:** Add a real colour picker, and copy that sounds human (#19) (9bd8a3d)
- **event:** Rebuild the event detail screen around what you opened it for (2d1f3e4)
- Make the calendar one screen you zoom, not five you navigate between (936c290)
- **widget:** Add a month widget, and say where the agenda widget's events are (80a259d)

### Fixes

- **ui:** Let the app answer before it finishes animating (1fffbff)
- **month:** Swipe the month sideways only (e1a4d4b)
- **month:** Make one gesture move one month, and move it visibly (44e0005)
- **editor:** Stop the editor pushing an all-day event's end date out by a day (ae62f52)
- **agenda:** Give the agenda window edges to page against (f2c390f)
- **ui:** Hold the page still underneath the screens that slide over it (830ac96)

## 0.9.1 (2026-08-17)

### Fixes

- **build:** Keep the constructor R8 was stripping out of WorkManager's database (#18) (7210cb3)

## 0.9.0 (2026-08-17)

### Features

- **ics:** Add .ics import and export (#8) (a907786)
- **ics:** Round-trip recurrence exceptions through .ics; add Material You toggle (#10) (23c3b0b)
- **agenda:** Revamp the agenda around pinned month headers (#11) (00840c6)

### Fixes

- Repair reminder loss, timezone re-anchoring, forced-theme colors; modernize toolchain (#5) (4608dce)
- Repair recurring-reminder loss, duplicate local calendars, and week-view anchor/alignment (#6) (0d88cbf)
- Repair reminder misfires, stale alarms, and locale-frozen weekday labels (#7) (7358d7d)
- Repair reminder, recurrence, permission, and locale defects; dedupe view-model plumbing (#9) (9c10700)
- **reminders:** Make reminders arrive, and say why when they do not (#15) (b0d7cf9)

## 0.8.0 (2026-07-09)

### Features

- Rename the app from Calendarium to Foscal (bae8716)
- **icon:** Replace app icon with the chambered-ammonite mark (8af7fa2)

## 0.7.0 (2026-07-08)

### Features

- **month:** Add vertical swipe month navigation and tighten month grid (2bc6485)
- **event:** Make event location tappable to open in maps (1fc8e55)
- **editor:** Autocomplete event location from the user's own history (2246eea)
- **editor:** Add opt-in OpenStreetMap location picker (b783976)
- **event:** Show event location on an in-app OSM map when maps are enabled (4f64db9)
- **onboarding:** Polish onboarding personalization (4adcc51)
- **icon:** Redesign app icon and polish onboarding reveal (8a523a4)

## 0.6.0 (2026-07-08)

### Features

- **search:** Improve agenda search and recurring deep links (285394f)
- Add week drag interactions and a month jump; bump to 0.6.0 (f430e2e)

### Fixes

- **agenda:** Harden agenda and search paging (d89e3d9)
- Refresh date state at midnight (716c736)

## 0.5.0 (2026-07-07)

### Features

- **settings:** Add a Settings tab with accent picker, theme mode and 12/24h clock; bump to 0.5.0 (77f3fc4)

## 0.4.0 (2026-07-07)

### Features

- **timeline:** Add a today-column tint and current-time label (c095d77)
- **timeline:** Render all-day events as spanning bars in week and day view (6be8cfb)
- **ui:** Refresh theme palette, onboarding flow, and month/week views (a55e0f9)
- **ui:** Adopt the new design system: fonts, icon, month restyle, full-screen Settings (9b9bb36)
- Make event detail full-screen and the month view swipeable; bump to 0.4.0 (0e99eee)

### Fixes

- Stop the crash rendering events that start after 23:45 (a11983d)
- Stop events ending at midnight spilling into the next day (cb6cb84)
- Stop duplicate LazyColumn keys for repeated recurring occurrences crashing the app (455e39f)
- Remove the white strip above the bottom nav bar (5891b0c)
- **timeline:** Sentence-case the all-day schedule label (c4e859a)

## 0.3.0 (2026-07-07)

### Features

- **widget:** Add a home-screen agenda widget and quick add; bump to 0.3.0 (fe10ce4)

## 0.2.0 (2026-07-07)

### Features

- **month:** Scroll continuously by week with month snap and adjacent-month fade (a0a88ba)
- **search:** Add event search across title, location, and notes (c23aefa)
- **editor:** Add interval, end date/count and by-weekday to the recurrence editor (ab328fd)
- **recurrence:** Add "this and following events" scope to edits and deletes (4097c2b)

### Fixes

- Render multi-day and spanning all-day events on every day they cover (5c21719)
- **month:** Snap flings to week rows so manual scroll never lands mid-day (091f5b1)
- **month:** Make settle-snap survive interrupts so manual scroll lands on full months (a7a5b6b)
- **event:** Stop the NPE opening the event detail sheet; bump to 0.2.0 (e7b1cea)

## 0.1.0 (2026-07-06)

### Features

- Add the read-only MVP with onboarding (d903852)
- **editor:** Add full event editing (b8c238a)
- **event:** Convert event detail to a bottom sheet (3fa583d)
- **timeline:** Add Week and Day timeline views, and month swipe (db0d028)
- **month:** Fill adjacent-month days greyed, top-left align day numbers (6c8c38c)
- **month:** Polish the month view and make reminder notifications work (4dda5cb)
- **timeline:** Redesign timeline views and fix reminders (866ff42)
- **timeline:** Draw solid colors and responsive event blocks (cfa1217)
- **timeline:** Wrap week view titles over several lines; fix day view text clipping (0ca7436)
- **settings:** Remove location from timeline blocks; add notification settings (1b9049e)
- Fix first-run crash, wire real colors, full recurrence, notifications (ec3cde7)
- **ui:** Add app-wide animations: nav transitions, tab slide, DayCell colors, crossfades (730cd73)
- **month:** Switch HorizontalPager to VerticalPager (55b539a)

### Fixes

- **month:** Show all events on a day tap; make Settings a bottom sheet (6f00a8f)
- **timeline:** Hide redundant time labels in week view; fix day view bottom padding (83557f4)
- Stop ContentResolver calls throwing SecurityException before permission (65f1895)
- Stop safe* methods calling themselves recursively (4a691d2)


