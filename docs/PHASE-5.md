# Phase 5 • Local Android release candidate

**0.5.0-rc1, version code 8** is for local evaluation. No store release, hosted build or Firebase deployment is part of this workflow.

| Variant | Android application ID | Signing and data |
| --- | --- | --- |
| Thakkir Dev | `com.thakkir.poc` | Debug key. Existing development data upgrades in place. |
| Thakkir RC | `com.thakkir.poc.rc` | Separate local test key. Optimized with R8 and resource shrinking. Starts with its own storage. |
| Original app | `com.thakkir.app` | Reserved. No production build or signing override is configured. |

## Build and sign locally

Use the [project prerequisites](../README.md#build), PowerShell 7 on Windows and an Android SDK with Build Tools 36.0.0. Set `JAVA_HOME` and `ANDROID_HOME`. From the project root run the following. The first dependency resolution can require Maven access. Add `--offline` when the dependencies, including the Compose mapping tool, are cached.

```powershell
.\gradlew.bat --no-daemon --no-scan --max-workers=1 "-Dorg.gradle.jvmargs=-Xmx2048m -XX:MaxMetaspaceSize=768m -Dfile.encoding=UTF-8" "-Pkotlin.compiler.execution.strategy=in-process" :androidApp:assembleRelease :androidApp:bundleRelease :androidApp:lintRelease
```

Run this next command **once on a new workstation** to initialize a local candidate identity. Skip it if this Windows account already has the key.

```powershell
.\tools\Sign-LocalCandidate.ps1 -InitializeKey -KeyOnly
```

Use the existing identity for every update on the same test device.

```powershell
$out = Join-Path $env:LOCALAPPDATA 'Thakkir\Releases\AndroidRC'
.\tools\Sign-LocalCandidate.ps1 -OutputDirectory $out
.\tools\Test-AndroidPackage.ps1 "$out\Thakkir-RC.apk"
.\tools\Test-AndroidPackage.ps1 "$out\Thakkir-RC.aab"
Get-Content "$out\SHA256SUMS.txt"
```

The script checks the candidate package, signs the APK with [apksigner](https://developer.android.com/tools/apksigner) and the bundle with JDK jarsigner, compares their signing certificate digests and checks APK alignment. Keep the matching `androidApp/build/outputs/mapping/release/mapping.txt` with the local build. It supports decoding [optimized stack traces](https://developer.android.com/build/shrink-code). The archive test checks uncompressed text and audio digests, notices and the ELF load segment alignment of each bundled library. See the [Android page size guide](https://developer.android.com/guide/practices/page-sizes).

The test keystore, public certificate and Windows user-protected password live under `%LOCALAPPDATA%\Thakkir\Signing\AndroidRC`. Keep these files outside version control. The certificate identifies the candidate, never the production app. Losing access to this key interrupts in-place updates. Export test data before changing identities.

## Install and assess

With one authorized device connected, install the APK. The AAB is a separate local build artifact.

```powershell
adb install -r --no-incremental "$out\Thakkir-RC.apk"
adb shell am start -W -S -n com.thakkir.poc.rc/com.thakkir.poc.MainActivity
adb shell dumpsys meminfo com.thakkir.poc.rc
```

- Check the launcher label, text direction, counter write and persistence on process restart. Open all six tabs. Check the Quran index, Arabic text, offline books and Settings → Privacy & licenses. Keep real reminders off during a smoke test.
- Run the [automated suite](../README.md#device-verification) on Thakkir Dev. The optional notification tests require permission and no active reminders. They use quiet channels. The short timer test stops the activity while the process remains alive. The planner and prayer tests inject due tokens to exercise delivery guards.
- Test upgrades using the same signed package. Use [reviewed local exports](BACKUP.md) to transfer between packages. Neither variant signs into legacy accounts. Older web and mobile clients included Firebase Authentication and Firestore. A local snapshot may lack changes that only exist remotely. Preserve the original installation and verify imported totals and records before relying on an export.

## Local verification on December 31, 2026

The final build used the local Gradle cache with `--offline`. Android lint completed for both variants. Each variant reported 11 version suggestions and 12 Kotlin extension recommendations. There were no errors.

| Check | Result |
| --- | --- |
| Host tests | 31 Kotlin and 15 Node checks passed. These cover Room upgrade paths, backup examples, Arabic content and references, date boundaries, text contrast on both palettes and release notices. |
| Physical phone | Samsung SM-A077F, Android 17, API 37, 4 KB memory pages. The Dev install upgraded from 0.4.0-dev to 0.5.0-dev without clearing storage. |
| Instrumentation | All 18 tests passed in 92 seconds on Dev, including opt-in quiet notification tests. Zero failures or skips. Earlier runs exposed timing and focus sensitivity. The final tests wait for the visible header and check the reminder schedule against request time. |
| Accessibility | Inspected English light and Arabic dark layouts, larger text, reader and counter screens, and notice direction. The tests inspect the search field label, the two text size control labels and minimum 48 dp dimensions. The palette check covers text colors on the main reading backgrounds. |
| Offline operation | Neither installed APK declares internet or location permissions. Cold starts and content checks ran with wireless debugging connected. Quran verification and parsing run off the UI thread when first needed. |
| Packaging | Compiled a release APK and AAB. Verified matching test certificates, APK zip alignment, seven content and audio hashes, seven notice files and eight ELF libraries in each archive. The inventory covers 137 resolved external module coordinates. |
| Installation | Both installed APKs matched their respective local files by SHA-256. The signed candidate updated over the earlier test using the same key. |

### Startup sample

Four force-stopped process launches per build with `adb shell am start -W -S`. Values are Activity Manager TotalTime, in milliseconds. These are single-device samples, with warm filesystem caches and no claim of statistical significance. PSS is one memory snapshot after the fourth launch.

| Build | Runs (ms) | Median (ms) | PSS (KiB) |
| --- | --- | ---: | ---: |
| 0.4.0-dev | 1449, 1173, 1143, 1192 | 1182.5 | 141949 |
| Initial 0.5.0-dev | 1499, 1300, 1196, 1165 | 1248 | 124188 |
| 0.5.0-rc1 | 509, 564, 585, 706 | 574.5 | 59242 |

The measured RC APK was 10,167,135 bytes versus 21,228,938 bytes for the Dev APK. The RC is optimized and non-debuggable. The measurements include the effects of different build types and app data. The initial 0.5.0 Dev sample had a slightly higher median launch time than 0.4.0 Dev. The first launch after installing the final RC update took 1,483 ms before the four-run sample.

On the signed RC, the counter survived replacement of the earlier candidate and process restarts. Android notification permission remained off for this package. The automated suite ran on the Dev variant. Device identifiers, captures, local test keys, APKs, AABs, mapping files and raw logs stay outside Git.

### Follow-up RC interface check

After the clean signed rebuild and in-place update, the RC cold-started in 1,138 ms (Activity Manager TotalTime, one sample). The Arabic home showed a zero counter, which remained zero after force-stop and restart. The six bottom tabs opened. The Quran index and Al-Fatiha reader rendered Arabic text and controls. Settings and the privacy/license page opened, and switching to English changed the interface to left-to-right. Arabic was restored before leaving the app. Notification permission stayed off and no reminders were sent.

A release-target Compose instrumentation run was attempted with the signed test APK. The runner stopped before test assertions because R8 removed `androidx.compose.ui.platform.InfiniteAnimationPolicy` from the optimized RC process. The 18-test automated suite passed on Dev. The RC-specific Compose test is deferred from local phase completion. App-only UI hierarchy captures, local builds and test logs remain on the workstation.

## Local phase completion

Phase 5 is complete for local Android evaluation. This does not approve a production package or distribution. The original application ID stays reserved, and no new cloud build or Firebase environment was created. The original Firebase project was not changed. Production gates remain listed below.

## Review boundaries

[Content register and samples](CONTENT.md) · [Privacy and data flow](../PRIVACY.md) · [Third-party notices](../androidApp/src/main/assets/licenses)

The release pre-build compares the resolved runtime module coordinates with the packaged inventory. It does not infer rights from file extensions or grant new rights to third-party material. The inventory includes transitive and platform-specific Android artifacts. Recheck upstream licensing and notices when updating dependencies.

### Before production distribution

1. Verify control of the original package with the owner and compare the historical signing certificate with the installed release or Play Console. Check both the app signing and upload certificates if Play App Signing was used. Firebase project information alone cannot sign an Android update. See [Android app signing](https://developer.android.com/studio/publish/app-signing).
2. Obtain qualified review of the religious material, references, frequency, date assumptions and local prayer times. Review applicable third-party terms for the intended distribution.
3. Complete a [TalkBack walkthrough](https://developer.android.com/develop/ui/compose/accessibility/testing), test a magnetic compass on equipped hardware, and run on older Android versions and a physical 16 KB page-size device.
4. Verify audible Adhan behavior, reboot recovery, exact alarm permission changes and extended [idle and battery restrictions](https://developer.android.com/training/monitoring-device-state/doze-standby) on a dedicated device. Do not rely on a short foreground or stopped-activity test for overnight delivery.


