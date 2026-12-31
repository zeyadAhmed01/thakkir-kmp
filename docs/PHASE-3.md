# Android worship features · 0.3.0-dev

Builds and tests run on the local PC. The development app has no network or location permission. A source link opens the external browser only when tapped.

## Prayer times and worship log

1. Open **Prayers → Location**. Select Cairo, Alexandria, Makkah, Madinah, Dubai, London or New York. For other locations enter a name, decimal coordinates, IANA time zone and calculation method. East and north are positive. Use a matching local time zone. The latitude range is −65° to 65°. Verify high-latitude times and local adjustments before relying on them.
2. The highlighted row shows the next prayer. After Isha, the timetable adds tomorrow’s Fajr. The log uses the selected place’s Fajr as its day boundary, including across daylight-saving changes.
3. Open **Prayer log**. Record fard, sunnah, remembrance, makeup or place for each prayer. Record Duha, Witr, night prayer and fasting separately. Tap an active entry again to undo. Use Previous, Next or Today to correct an earlier date. The five-prayer total counts only checked fard entries. Blank days stay unrecorded. The app applies no penalties.
4. Open **Qibla**. The number is clockwise from true north for the saved coordinates. A reliable rotation vector and magnetic sensor enable automatic rotation with magnetic declination and display orientation compensation. With no reliable heading, use a map to align the top of the phone to true north. The arrow is fixed in this mode.

## Recurring prayer alerts

- Alerts start off. Grant Android notification access, then select individual prayers. The silent option keeps notifications enabled. **Mute all** cancels future prayer alerts. The earlier test notification has separate controls.
- **Adhan** selects a sound channel at prayer time. Preview starts and stops the bundled field recording. Optional early reminders (5, 10 or 15 minutes) and an Iqamah reminder (+15 minutes) use the quiet channel. Android’s sound, channel and Do Not Disturb settings apply. Notification playback may end early.
- The planner keeps one next event per prayer and alert type. It replaces changed times and ignores stale, duplicate and more than ten-minute-late deliveries. It recalculates on app resume, boot, app update, clock or zone change, and exact-alarm permission grant. Backup restore never grants access or turns on an alert.
- Precise scheduling is optional in Android settings. Without this access, Android may defer alarms. A timer can dispatch the same pending intent while the process is running. After force-stop or revoking exact-alarm access, reopen the app. See [Android alarm behavior](https://developer.android.com/develop/background-work/services/alarms/schedule).

## Reading and remembrance

Search the Quran by number, Arabic name, Latin label or verse reference. Arabic digits work too. The reader follows the visible verse when scrolling stops. **Mark read** and bookmarks are independent. Reading progress counts complete pages and chapters across the entire text. The text size controls apply to the open reader.

Adhkar includes 22 morning entries, 22 evening entries, six counters after each prayer, and personal entries. Counts stop at their targets and remain independent by day and group. The worship log is manually editable, so a count never silently changes a prayer record.

Choose a Sebha phrase above the dial. Each of the 18 built-in entries and each personal entry has its own total and goal. The fixed 33-bead ring cycles continuously. Changing a goal retains the current count. The original SubhanAllah total is preserved on upgrade.

See [sources](CONTENT.md), [backup and recovery](BACKUP.md) and [local build commands](../README.md).

## Local verification · 31 December 2026

The offline Gradle build passed all 23 Kotlin host tests. All eight Node checks passed. The signed debug APK passed signature and 16 KB alignment checks. The installed APK and local build had the same SHA-256. All three packaged content files matched the original digests after extraction.

On an Android 17 Samsung SM-A077F, the full instrumentation run passed **12 tests with zero skipped**. The run exercised temporary database persistence, import and rollback, city selection, prayer history and corrections, Qibla, morning, evening, custom and post-prayer Adhkar, independent counters, Quran lookup, reading progress, bookmarks, resume and a muted audio decoder. The opt-in tests exercised silent notification delivery, next occurrence scheduling and cancellation. Recurring alerts were off after testing.

Arabic screens were inspected in the dark palette. A separate tap in the installed application confirmed the Cairo manual Qibla guide at 136.1° from true north. This device lacks a magnetic compass. Exact alarm access was left unchanged. No phone screenshots, exports, credentials, signing keys or APKs are included in the repository.

## Verification scope

The local suite covers the original database migrations and backup tests, version 1 rollback, independent counter bursts, Fajr boundaries for twelve months in seven cities, Cairo and Alexandria timetable comparisons, three reference bearings, and daylight-saving alert planning. Desktop checks independently validate text identifiers, pages, audio bytes and stable collection IDs.

To run all instrumentation including the two opt-in silent notification tests, start with notification permission granted, recurring alerts off and no test pending.

```bat
adb shell am instrument -w -e notification true com.thakkir.poc.test/androidx.test.runner.AndroidJUnitRunner
```

Release checks remain for an actual magnetic compass, exact-access timing, overnight Doze, reboot and manufacturer battery restrictions, audible channel behavior, additional regions and religious review. Calendar-dependent Ramadan, fasting and task reminders belong to the later calendar and task features.
