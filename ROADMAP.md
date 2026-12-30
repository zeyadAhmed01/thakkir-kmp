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

**Desktop verification.** Both APKs built offline. All 17 Kotlin host tests and five additional SQLite and legacy export checks passed. The SQL checks run the generated version 1 and version 2 upgrade statements against in-memory SQLite. They do not exercise Android's file picker or the actual device database.

**Device verification pending.** Run the Phase 2 APK as an upgrade on the paired Samsung. Check the existing count, language and permission, both layouts at normal and large type, rotation, cold start, the system picker and the isolated Android import tests. No user backup is needed. The Phase 1 results above apply to the previous build only.

Apple work is excluded by request. No cloud build environment is configured.

## Later milestones

| Milestone | Deliverables and checks |
| --- | --- |
| 3 · Core features | Prayer tracking, manual location, offline prayer calculations, reminders and Adhan, Qibla, Adhkar, Sebha and Quran reading, bookmarks and progress. Verify calculations and offline content integrity before users rely on them. |
| 4 · Remaining features | Hijri calendar, Hadith, supplications, Khatmah, Prayer Journey, tasks, statistics and achievements. Review scoring, exemptions, missed-prayer estimates and voluntary targets before copying legacy rules. |
| 5 · Release readiness | Verify software and content licensing, fonts, recordings and attributions. Test accessibility, offline launch, migration, performance and real-device behavior on Android. Verify ownership of the production identifier and signing keys before any release. |

The original app contains two short placeholder audio files. Production Adhan playback and background delivery need separate device tests. No live user history, religious corpus or signing credentials are required for this prototype.
