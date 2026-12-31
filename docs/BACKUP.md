# Local backup and recovery

Backups are **unencrypted**. They may include prayer records, tasks, bookmarks or a saved location. Keep them on a trusted local device. Do not attach personal backups to issues, logs or commits.

## Use the Android app

1. In Settings, export the current backup before importing anything. Select a new local JSON file. The app asks the system document picker for local providers only. No broad storage access is requested.
2. Choose **Preview & import**. Select a separate input file. The app reads at most 2 MiB with strict UTF-8 decoding, checks the envelope and fields, and shows the current and proposed total, language, theme, text size, city, number of bookmarks and number of recorded prayers. A preview has no database side effects. Cancel or Back discards it.
3. Review the result. Only **Import** applies it. A conflicting state change invalidates the preview. The original file is never modified by import. Keep the web app and its storage until you have verified the result.
4. Reopen the app. Verify count, settings and the retained web payload by exporting to another file. **Undo import** previews the previous state. Confirming it also discards subsequent changes. There is one persistent undo slot. Another import replaces it.

## Transfer from a legacy installation

On the original Thakkir site, export the raw value of `thakkir_state_v2` or the earlier `thakkir_state` from browser storage. Alternatively, review and run [the optional local export helper](../tools/export-legacy.js) in the original site's developer tools. It reads the main state and only the named calendar, adhkar, custom counter and audio keys. It downloads a JSON copy and does not clear the old app. The helper prefers the newer key when both exist. Save both separately if they diverge. Keep the original files, especially when the two-megabyte limit prevents import.

The Android importer accepts the following formats.

| Format | Handling |
| --- | --- |
| [Raw web state](../examples/web-raw.json) | Requires a recognized legacy state key. |
| [Version 2 data envelope](../examples/web-v2.json) | Reads the `data` object. |
| [Version 2 Zustand store](../examples/web-zustand.json) | Reads the `state` object. |
| [Android version 1](../examples/android.json) | Restores count, language, theme, larger text and an optional retained web payload. |
| Android version 2 | Includes the above plus manual location, calculation method, worship log, goals, counters, daily Adhkar, custom items, reader progress and bookmarks. |
| Android version 3 | Adds events, Hijri adjustment, fasting selections, reading plan, completed readings, favorite references, daily and range tasks, progress, targets, makeup count, exemptions and grace days. |

New exports use version 3. A version 2 restore replaces planner records with their defaults. A version 1 restore replaces the state with its original settings and default worship data. The existing one-step rollback works across this upgrade. Statistics, points and badges are recomputed from records. The offline texts are bundled with the APK. Android alert categories remain device preferences. If already enabled, future times follow the restored city.

For web imports, item `sebhaProgress["3"]` is the legacy default SubhanAllah counter. Other matching built-in IDs 1–18 also map independently. No counters are added together. A valid Quran bookmark is added and becomes the resume point. If this item is missing, the current total stays. Only a valid light or dark theme overrides the current theme. Language and text scaling remain unchanged. Legacy tasks, event sidecars, scores and age-based estimates stay in the retained archive. They never silently become active reminders or makeup obligations. All web fields, including separately exported extras, are preserved as structured JSON in the local archive. Re-export retains this archive. Archive-only fields are not activated, scheduled, rendered as markup or evaluated. They require feature-specific validation before later use. Each import replaces the active archive. A native backup with `legacy: null` has no web archive.

Android notification and alarm permissions, recurring alerts, pending test notifications, device test delay and test mute are device-specific and are never granted or scheduled by importing a file. The rollback slot itself is excluded from exports.

## Integrity checks

The importer rejects invalid UTF-8, oversized or excessively nested input, duplicate keys, unknown versions, ambiguous envelopes, invalid settings, negative or fractional counters and malformed supported field shapes. Backup files are user-selected data, not authenticated documents. Imported content is private to the Android package. Always verify the preview.

Room schema 1 used `counter`. Schema 2 renamed it to `sebha_counter`. Schema 3 adds nullable preferences, legacy and rollback columns. At first launch, an existing Phase 1 language preference seeds the new fields. A single ordered writer serializes taps, settings changes and restore. The pre-import snapshot and proposed state are written in one SQLite row and read back before success is shown. No destructive migration fallback is enabled. Tests use temporary databases and synthetic documents.
