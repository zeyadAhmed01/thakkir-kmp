# Behavior inventory and migration decisions

See [Phase 3](PHASE-3.md) and [Phase 4](PHASE-4.md) for Android behavior and test scope. A planned feature remains open until its acceptance check passes on Android. Web behavior is evidence, not approval of religious or scoring policy.

## Source comparison

Compared the original root `src` and workspace `apps/web/src` by relative path and file contents. Of 83 shared paths, 77 have identical bytes. Six differ. The workspace also contains `moment-hijri.d.ts`, a type declaration without runtime behavior. Use the workspace as the baseline for the six decisions below. Preserve both source trees unchanged. Relative paths in this document refer to the legacy source, which is separate from this repository.

| Source file | Difference and decision | Acceptance check for the port |
| --- | --- | --- |
| `components/PrayerJourney.tsx` | Workspace restricts prayer IDs and reuses a typed five-prayer list. Keep all five in regular mode, keep selected targets in gradual mode. | A one-prayer goal survives editing. Regular mode restores five valid IDs. |
| `components/SmartReminders.tsx` | Workspace captures prayer times and guards missing status. Use one valid schedule per evaluation and keep the three-miss condition. | Missing times produce no alert. Completed prayers do not prompt. |
| `features/adhkar/AdhkarContent.tsx` | Workspace captures the location before asynchronous use. Preserve a stable location per request. | No location does not throw. Ignore results for an obsolete city. |
| `features/home/HomeContent.tsx` | Workspace initializes the time input to local HH:mm and reads the schedule once. Preserve the default as a draft. | Do not schedule until the user saves and enables a reminder. |
| `pages/Calendar.tsx` | Workspace types Moment dates and orientation events. Preserve date selection, not the browser event implementation. | Rotation retains the selected civil day and unsaved event. |
| `pages/Sebha.tsx` | Workspace adds typed items and excludes task-backed items from the custom list. Keep IDs stable and task progress separate. | A task cannot be duplicated as a custom dhikr. ID 3 maps to the current counter. |

## Feature matrix

| Legacy area and evidence | Behavior to preserve or review | Kotlin status | Android evidence or next acceptance check |
| --- | --- | --- | --- |
| Layout, Profile, UI slice | App language, theme and navigation. The Android app adds system theme and larger type. | Foundation | Switch RTL/LTR, light/dark/system, restore selected tab, Back and settings. |
| App store and migration | Read the old state or v2 data/state envelope without deleting the original. | Foundation | Test preview, malformed input, cancel, import, export, restart, rollback, stale review and database upgrades. |
| Home, prayer slice | Five fard statuses, sunnah, adhkar, location, makeup, voluntary prayer and fasting. Operational day changes at Fajr. | Per-day log, manual corrections and Fajr boundary | Midnight and Fajr tested. Next verify idempotent daily rollover, undo and historical totals. |
| Prayer schedule, AlAdhan client | Method 5 baseline, manual city, GPS only by consent, local zone, DST and Qibla. | City presets, manual coordinates and Qibla | Two Cairo fixtures tested. Compare additional cities and orientations to independent references. |
| Notification planner and scheduler | Prayer at start, Iqamah +15 min, Ramadan Taraweeh +45 after Isha, previous evening fasting prompt at 20:00, tasks 09:00/21:00 and event-specific times. | Separate prayer and planner alert preferences | Denial, time change, mute and a silent notification checked. Test deduplication, reboot, battery restrictions and tomorrow's Fajr before release. |
| Sebha and tasks | Built-in and custom dhikr, goals and task counters. Web awards one point per tap and completion bonuses of 10 or 50 for tasks. | Independent goals and a shared tasbeeh task counter | Burst, cancel, reset and restart tested. Task progress is shared with the picker. Reversal removes the matching bonus. |
| Adhkar and post-prayer Adhkar | Morning, evening, per-prayer counts, custom content and completion. | Daily lists, post-prayer groups and custom counts | Test separation of daily and per-prayer progress, repeated completion, RTL and reset boundaries. |
| Quran and audio context | Reader, pages and surahs read, bookmarks, preferred reciter, playback position. | Offline reading, resume, marks and progress. Reciter audio deferred | Verify content licensing, integrity, resume and offline behavior. |
| Khatmah and reading goals | Start date, target days, last page and completion count. | 604-page plan, targets, restart and corrections | Check final page, restart and day rollover. |
| Calendar and fasting | Hijri/Gregorian dates, user events, recurring fast reminders including white days, Ashura and Arafah. | Umm al-Qura, date adjustment, events and opt-in reminders | Verify local dates and calendar authority before sending reminders. |
| Hadith and supplications | Browse and read Arabic collections. | Offline Bukhari, Muslim, Quran and supplication sections | Verify texts, references, redistribution rights, search and offline availability. |
| Journey and profile | Regular and gradual targets, missed prayers and makeup, struggling mode, streak grace and plant health. | Regular, gradual and recovery modes with manual targets | Verify each goal and recovery path after owner decisions below. |
| Tasks and gamification | Ranges, repeats, counts, completion and points. Bronze, silver at 50,000, gold at 250,000 and diamond at 2,000,000. | Daily and range goals with reversible progress | Verify repeat rollover, level boundaries and reversal without duplicate awards. |
| Statistics, badges and history | Daily snapshots, achievements and streaks including masjid streak. | Weekly history, aggregate statistics and eight derived badges | Recompute against a fixed history and check missing days. |
| Mobile scaffold | Authentication, analytics, synchronization and native integrations existed as infrastructure. | Local-only Android by default | No remote dependency, account or network permission. Review separately before adding services. |

## Sensitive rules to review before release

The [development defaults](PHASE-4.md) use manual targets and positive awards only. The following legacy choices remain subject to review.

- The old missed-prayer estimate assumes age ten. Decide whether estimates should exist and who supplies the starting date. Do not infer liability during import.
- The Ramadan rollover deducts 1,000 points for an unchecked fast. Distinguish unrecorded days, valid exemptions and voluntary tracking before introducing deductions.
- Clarify whether non-target prayers can reduce points, streaks or plant health in gradual mode. Confirm makeup and grace rules independently.
- Confirm voluntary targets, bonus amounts and reversal policy. The existing Qiyam and Duha controls change points in steps of ten.
- Confirm whether a global mute means silent delivery or cancellation for each reminder category. Test mute cancels the test. The separate prayer mute cancels recurring prayer alerts.

The original audio placeholders do not establish a right to distribute full Adhan recordings. Production features and the source of each text, font and recording remain separate release gates.
