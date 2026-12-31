# Thakkir • ذَكِّرْ

Thakkir is an offline Kotlin Multiplatform app for daily worship. The Android development build uses the separate ID `com.thakkir.poc`. Arabic and English interfaces are included.

**Android 0.5.0-rc1** is a local test candidate. [Build, sign and verify it](docs/PHASE-5.md). Thakkir RC uses `com.thakkir.poc.rc` and keeps its data separate from Thakkir Dev. The original production identifier remains reserved.

[Roadmap](ROADMAP.md) · [Feature inventory](docs/PARITY.md) · [Backup format and recovery](docs/BACKUP.md)

## Using the app

- **Sebha** offers 18 built-in choices and custom dhikr. Choose a phrase, set its goal, then tap the dial. Each counter is independent. Reset requires confirmation.
- **Prayers** shows local times, a prayer log, Qibla and opt-in reminders. Select a city or enter coordinates and a time zone manually. The silent test is independent of recurring alerts.
- **Quran** searches by chapter name or number and supports references such as `2:255`. Bookmark, resume or mark verses read. Completed pages and surahs count only when all their verses have been marked.
- **Adhkar** tracks morning, evening, post-prayer and custom items. Swipe the category row to find each prayer. Counts restart at local Fajr.
- **More** opens Daily life. Use the dual calendar, custom events, reminders, tasks, Khatmah, Prayer Journey, searchable Arabic books, statistics and achievements. Read the [Phase 4 guide](docs/PHASE-4.md) for the scoring rules and verification scope.
- See the [Android guide and verification notes](docs/PHASE-3.md) and [content notices](docs/CONTENT.md).
- **Settings** switches language, follows the system theme or uses a light or dark palette, and offers larger text. The permissions row opens the app’s Android notification settings. Export and import use the local document picker.
- The app uses Android’s system typefaces for Arabic shaping. The layout mirrors with the selected app language. Theme and text settings persist across launches. Back closes a preview or language picker first, then returns to Sebha from another tab.

## License and privacy

Original Thakkir code and documentation are available under the [MIT license](LICENSE), copyright 2026 Thakkir contributors. The license excludes third-party software, religious texts, datasets and recordings. See the [content register](docs/CONTENT.md), [dependency inventory](androidApp/src/main/assets/licenses/modules.txt) and [packaged notices](androidApp/src/main/assets/licenses). On Android open Settings → Privacy & licenses.

[Privacy and local storage](PRIVACY.md) · [Contributing](CONTRIBUTING.md)

## Build

Use JDK 21 and Android SDK 37. Set `ANDROID_HOME` or use a local, untracked `local.properties`. Run the Gradle wrapper from the repository root. On Windows substitute `gradlew.bat` for `./gradlew`.

```sh
./gradlew --no-scan --no-daemon --max-workers=2 -Pkotlin.compiler.execution.strategy=in-process :androidApp:assembleDebug :shared:testAndroidHostTest :androidApp:assembleDebugAndroidTest
```

The wrapper uses Gradle 9.4.1 with distribution verification. Use JDK 21, Android SDK 37.0 and Build Tools 36.0.0. On a machine without cached dependencies, the first run needs access to Gradle, Google Maven and Maven Central. Add `--offline` after the first successful build to work from the local dependency cache. Keep the SDK path in the ignored `local.properties` or set `ANDROID_HOME`.

| Output | Location |
| --- | --- |
| Application | `androidApp/build/outputs/apk/debug/androidApp-debug.apk` |
| Instrumentation tests | `androidApp/build/outputs/apk/androidTest/debug/androidApp-debug-androidTest.apk` |
| Shared test report | `shared/build/reports/tests/testAndroidHostTest/index.html` |

## Additional PC checks

After the Gradle build, use Node.js 24 or newer to run `node --test tools/check-foundation.mjs tools/check-practice.mjs tools/check-planner.mjs tools/check-release.mjs`. This runs the generated Room migration SQL on disposable SQLite databases and checks all three web export variants with synthetic browser storage. It also validates offline assets, collection IDs, sampled prayer references, palette contrast and notices. Node is optional for Android development.

## Device verification

With one authorized Android device connected and unlocked, run these commands from the project directory with the SDK platform-tools on PATH. This installs the development and test packages and exercises only the development app.

```bat
adb install -r -t androidApp\build\outputs\apk\debug\androidApp-debug.apk
adb install -r -t androidApp\build\outputs\apk\androidTest\debug\androidApp-debug-androidTest.apk
adb shell am instrument -w com.thakkir.poc.test/androidx.test.runner.AndroidJUnitRunner
```

The notification tests skip unless explicitly requested. The settings and backup tests use temporary data. The file round trip requires API 29 or newer. On a development install with all recurring alerts disabled, [notification permission](https://developer.android.com/develop/ui/compose/notifications/notification-permission) granted and no active test, run the following to verify delay replacement, cancellation and a single post.

```bat
adb shell am instrument -w -e class com.thakkir.poc.ReminderTest,com.thakkir.poc.PracticeDeviceTest,com.thakkir.poc.PlannerDeviceTest -e notification true com.thakkir.poc.test/androidx.test.runner.AndroidJUnitRunner
```

With permission off, separately press **Send test** and deny the request. Verify the app reports that notifications are off and no test is pending. The Cairo screen test covers both languages and returns to the counter.

The language test restores the previous choice. The Sebha UI and database tests use disposable databases. The UI test checks touch input, Arabic digits, switching languages, cancellation and reset. The migration test opens a copy of the version 1 schema with a known value, applies the Room migration, queues increments and resets, and checks the saved values after reopening. Add `-e capture true` before the runner for optional app-only previews in the development app's private cache.

For a process restart check, start with an unused development counter at zero, tap several times, wait for the total, then run the two commands below. Confirm the same total appears. Reset, confirm, and repeat the restart to check zero. These commands stop only Thakkir Dev.

```bat
adb shell am force-stop com.thakkir.poc
adb shell am start -W -n com.thakkir.poc/.MainActivity
```

## Architecture

- `shared/src/commonMain` contains Compose screens, navigation, design tokens, the shared counter, Room persistence, prayer calculations and backup validation. The UI displays counts only after a successful write.
- `androidApp` owns the counter for the life of the process and hosts Android file selection, offline content decoding, compass sensors, alarms and notification delivery. It requests no location, broad storage or internet access.
- Keep all three schemas in `shared/schemas`. The host tests run on the JVM. Device tests cover migrations, settings, navigation, prayer layouts, a disposable JSON document and persistent rollback.
- Android targets API 37 and supports API 26 and up. The Android verification scope excludes Apple compilation and distribution.

## Prayer calculations

Open **Prayers** or **الصلاة** from the bottom bar. The date and five times follow the chosen place’s civil time, regardless of device time zone. The next prayer is highlighted. After Isha a sixth row shows the following morning's Fajr. The operational date used by the shared rules rolls over at Fajr. At 00:30 on January 15 it is still January 14. The timetable itself always labels the civil date.

The default city is Cairo at 30.0444196° N, 31.2357116° E and uses `Africa/Cairo`. It requires no GPS or network access. The [legacy method 5 definition](https://api.aladhan.com/v1/methods) gives the Egyptian angles of 19.5° for Fajr and 17.5° for Isha. [Adhan Kotlin 0.0.7](https://github.com/batoulapps/adhan-kotlin/releases/tag/adhan2-v0.0.7) supports offline calculation in shared Kotlin, was released in June 2026, and uses an [MIT license](ADHAN-LICENSE.txt) included in the debug APK. Its Egyptian preset adds one minute at Dhuhr. The comparisons cover two dates in Cairo and a winter day in Alexandria. National validation remains open.

| Cairo fixture, 2026 | Fajr | Dhuhr | Asr | Maghrib | Isha |
| --- | --- | --- | --- | --- | --- |
| [January 15, Al-Ahram](https://gate.ahram.org.eg/News/5455486.aspx) | 05:20 | 12:04 | 14:58 | 17:17 | 18:39 |
| January 15, calculated | 05:21 | 12:05 | 14:58 | 17:17 | 18:39 |
| [July 15, Al-Ahram](https://gate.ahram.org.eg/News/5769444.aspx) | 04:21 | 13:01 | 16:37 | 19:58 | 21:29 |
| July 15, calculated | 04:21 | 13:02 | 16:37 | 19:58 | 21:29 |

The Cairo regression checks allow one minute in either direction. For Alexandria, the [January 15 reference](https://gate.ahram.org.eg/News/5455486.aspx) gives 05:27, 12:10, 15:01, 17:20 and 18:43. That check allows two minutes. They also check both Cairo DST transitions, the instant of Fajr, muted prayers, adjusted times and the next morning's Fajr. Compare additional dates against an official local timetable before using this for prayer alerts.

## One-time local test

Choose **10 sec** or **1 min** and tap **Send test**. Android may ask for permission. Denying leaves nothing scheduled. Changing the delay while pending restarts the countdown. Mute cancels the pending test and removes its notification. Unmuting leaves it off until you request another test. The app requests a one-minute notification timeout. Android may keep it visible longer.

Only one test is scheduled. Recurring alerts require explicit selection under Prayers → Alerts. The native demo uses a process timer and one [inexact Android alarm](https://developer.android.com/develop/background-work/services/alarms/schedule) with a common delivery guard. Android can defer a background alarm. A test more than two minutes late expires. See the Android guide for recurring alerts and Adhan playback.
