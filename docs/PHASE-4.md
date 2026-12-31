# Daily life · Android 0.4.0-dev

Open **More** or **المزيد**. The nine cards share the existing local Room database, language, theme, text size and manual location. No account, network access or location permission is required. Data changes are recorded through the same ordered writer as the prayer log. Use [version 3 backup and recovery](BACKUP.md) to transfer the new records.

## Calendar and reminders

The calendar shows Gregorian and Hijri dates side by side. Move by month or enter a Gregorian date as `YYYY-MM-DD`. Tap a day to view observances, then add an event with its local 24-hour time. Event dots appear on the month grid. Tap an event date to jump back to it. Deletion needs a second tap.

The Hijri date uses [Android ICU Umm al-Qura](https://developer.android.com/reference/android/icu/util/IslamicCalendar.CalculationType#ISLAMIC_UMALQURA), calculated from the saved city's civil date. The app limits conversion to AH 1300–1600. Device tests compare the 2025 starts of [Ramadan](https://www.spa.gov.sa/w2272518) and [Shawwal](https://www.spa.gov.sa/fr/N2290426) with published Saudi announcements. The adjustment from −2 to +2 days also moves Hijri reminders. Confirm local moon sightings before relying on dates. The month grid changes at civil midnight. The worship log and daily counters use Fajr.

Reminders are separate from the existing prayer and Adhan controls. Each category starts disabled, remains on the device and uses a quiet Android notification. The app groups events at the same minute and omits personal titles from the lock screen.

| Category | Trigger in the saved time zone |
| --- | --- |
| Tasks | 09:00 and 21:00 while at least one current goal remains open |
| Events | The event’s chosen time |
| Fasting | 20:00 on the preceding evening for selected days |
| Taraweeh | 45 minutes after Isha on the evening before each Ramadan day |

Fasting selections cover Monday and Thursday, the white days, Ashura, Arafah and Ramadan. Optional fasting prompts are suppressed on the two Eids and 11–13 Dhu al-Hijjah. Select the days as well as enabling the category. Use **Mute all planner alerts** to cancel future deliveries. Android may batch or defer inexact alarms. The receiver validates the next pending time and suppresses duplicates and deliveries more than an hour late. Changing time, zone, city or relevant data rebuilds the schedule. The app also registers for boot and package replacement. Reopen after a force-stop.

## Books and supplications

Search by Arabic words or the source reference number. Western and Arabic digits work. The two Hadith tabs include 7,580 Arabic records from Bukhari and 7,360 from Muslim. Supplications offers 40 Quran passages and two sections with 230 related narrations. A star filters saved references in the current collection. Tap an entry for its full text, favorite, copy and share controls. Sharing opens the Android chooser only when tapped.

See [content provenance and reproduction](CONTENT.md). The library verifies the local assets before display. It does not supply legal rulings or certify the accuracy of the source edition.

## Khatmah and tasks

A Khatmah plan uses 604 pages and 1–604 days. The target is the cumulative page count rounded up. The next page opens in the reader. Confirm the last page finished or mark the day's target complete. Earlier unfinished pages remain in the target. Moving to page 604 adds one completion. Repeating the same update adds nothing. Correcting the final page reverses the completion. Starting a new plan keeps previous completions. The app keeps verse marks independent of the page plan.

Tasks support general, tasbeeh, Quran and Adhkar goals over inclusive start and end dates. A daily task starts a new counter at each Fajr. A range task keeps one total across the interval. **Previous** opens earlier records. **All & archived** includes upcoming, closed and archived tasks. Archive hides a goal and stops its prompts while retaining progress. The Sebha chooser shows active tasbeeh tasks with the same counters. Task counts are recorded explicitly. They never duplicate built-in or personal Sebha entries.

## Prayer Journey, statistics and achievements

- Regular mode targets all five prayers. Gradual and recovery modes accept a personal subset. The currently selected goals apply when recomputing personal streaks. The five-prayer and mosque badges require all five regardless of target.
- The prayer controls update the existing log. A grace or exempt day bridges an incomplete day without awarding credit. An unrecorded day earns no points. Missing a fast never subtracts points. The plant shows the share of recorded targets over the last seven days, excluding explicitly paused days.
- Set an optional manual makeup goal. No age or past liability estimate is inferred. The manual counter is separate from prayer-specific makeup marks. Statistics count both kinds of records. Pick an optional Witr, Duha or night prayer goal and mark it for the selected date.
- Weekly history uses the seven days ending today and can page backward. All-time totals, ranks and achievements are derived from the current records. Corrections, streak gaps and counter resets can change these totals.

### Development scoring defaults

| Recorded activity | Points |
| --- | ---: |
| Fard, Witr, Duha or night prayer | 10 per checked item |
| Saved Sebha count or task tasbeeh | 1 per count |
| Completed general, Quran or Adhkar task | 10 per occurrence |
| Completed tasbeeh task | 50 per occurrence in addition to its count |

Ranks begin at 0, 50,000, 250,000 and 2,000,000 for bronze, silver, gold and diamond. The eight badges track 30 and 365 five-prayer days in succession, 7 and 30 consecutive mosque days, 5,000 and 50,000 tasbeeh, and 1 and 5 completed readings. These are app progress indicators. Legacy penalties, historic scores and inferred obligations remain inactive.

## Verification

The December 31, 2026 Android development build passed 31 Kotlin host tests and 11 Node checks. The complete Samsung SM-A077F run on Android 17 passed 17 instrumentation tests with zero failures or skips. Both language layouts were inspected. The installed package matched the local debug APK byte for byte. Signature, 16 KB alignment and the seven packaged data and audio digests passed verification.

Run the [offline build, Node and Android commands](../README.md). The new phone tests use an isolated database for records, intercepted copy and share callbacks, and an opt-in quiet notification. The reminder test registers an actual Android alarm and simulates its due token to check the receiver logic, duplicate suppression, rescheduling and cancellation. Device screenshots and APKs stay local.

The release checklist still includes external religious review, local calendar differences, overnight battery restrictions, physical reboot delivery, accessibility and production signing.
