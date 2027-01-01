# Thakkir roadmap

The public repository contains the Android-first KMP project. Builds and tests run locally. Legacy app data, signing keys, device captures and machine configuration stay outside Git. The development app uses the separate ID `com.thakkir.poc`.

## Android milestones

| Stage | Evidence |
| --- | --- |
| 0A · Preserve the legacy project | Local source, private configuration and Git archives were restored and checked against the originals. Dependencies and tools have a separate local archive. |
| 0B · Windows tooling | JDK 21, Gradle 9.4.1, Android Studio, Android SDK 37.0 and ADB are installed locally. |
| 0C · Physical device | The Samsung SM-A077F, running Android 17, was verified over wireless ADB. |
| 1A · Android build | Isolated KMP project, signed debug APK, shared host test and clean offline rebuild. |
| 1B · Shared UI | English LTR and Arabic RTL verified on the Samsung phone. Three shared tests and one Android UI test passed. A separate process restart retained Arabic. English was restored afterward. |
| 1C · Sebha and local persistence | Five shared tests and three Android tests passed on the Samsung. Rapid taps, language switching, reset and cancellation, Room migration and reopening were verified. The live count survived a process restart. The APK has no internet permission and the offline build passed. |
| 1D · Prayer times and native notifications | Cairo method 5 preview in English and Arabic. Ten shared tests and five Samsung tests passed. Both DST transitions, the Fajr boundary, tomorrow's Fajr, denial, delay changes, mute and a native notification were checked. See [reference comparisons](README.md#cairo-prayer-preview). |

## Phase 2 • Foundation

The implementation covers the [web feature inventory and six source decisions](docs/PARITY.md), three-tab navigation, Arabic typography and RTL, light/dark/system themes, larger text, notification permission status, rotation and Back handling. The [backup and migration guide](docs/BACKUP.md) covers Room 3, file selection, preview, validation, re-export and one-step undo.

**Complete for Android.** The public source was cloned and built offline. All 17 Kotlin host tests and five additional desktop checks passed, including the actual SQL generated for both database upgrade paths and three legacy export variants.

**Device verification.** The Phase 2 update preserved the existing counter, language and notification permission on an Android 17 Samsung. All nine instrumentation tests passed on the final run, including an isolated file round trip, stale-preview rejection, rollback after database reopen, language switching, activity recreation and a one-time notification. The system import and export pickers were opened and canceled without selecting personal files. The notification settings link and a cold restart were checked separately.

The light and dark layouts, large text and Arabic and English screens were inspected. Full screen-reader testing, broader devices and production prayer delivery remain release checks. The web import preserves unmapped records for later features.

Apple work is excluded by request. No cloud build environment is configured.

## Phase 3 • Android worship features

The [Android guide](docs/PHASE-3.md) covers manual location and offline calculations, prayer history, recurring alerts and Adhan, Qibla, Adhkar, independent Sebha counters, and Quran reading, bookmarks and progress. See [offline content sources](docs/CONTENT.md) and [version 2 backups](docs/BACKUP.md).

## Phase 4 • Daily life

[Feature and test guide](docs/PHASE-4.md) · [Content provenance](docs/CONTENT.md) · [Backup recovery](docs/BACKUP.md)

The Android development build adds calendar events and reminders, offline Hadith and supplications, a Khatmah plan, Prayer Journey, tasks, statistics, levels and eight achievements. Scoring is reversible. There are no estimated missed prayers or automatic point deductions for unrecorded days.

## Phase 5 • Android release preparation

[Local candidate, signing, verification and remaining release checks](docs/PHASE-5.md) · [Privacy](PRIVACY.md) · [MIT license](LICENSE)

**Complete for local Android evaluation.** Thakkir RC is a separately signed, optimized local test build. The build, package checks and phone evaluation are complete. Dev instrumentation, host and Node checks passed. The release-target Compose instrumentation test is deferred; its R8 test-runtime issue is recorded in the release guide. Builds, signing material and phone captures stay local.

No cloud build or Firebase environment was created. The original app and its existing Firebase project were not changed. The production identifier remains reserved. Production distribution still requires the historical signing identity, qualified content review, TalkBack and older-device checks, and dedicated-device alarm, reboot and idle testing listed in the release guide.

