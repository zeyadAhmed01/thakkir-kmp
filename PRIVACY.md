# Privacy in Thakkir for Android

Thakkir Dev and Thakkir RC each keep a separate app database and preferences on your device. They work offline without signing in. Neither package requests internet access, uses Firebase or includes advertising, analytics or a crash reporting service.

## What stays on the device

- The app saves your chosen language, appearance, counters, custom text, prayer history, goals, plans, calendar entries, bookmarks and reading progress. An import can also keep a recovery copy of your earlier data.
- Your selected place, coordinates and time zone are used for calculations. The app never requests GPS access. Opening the compass can read direction sensors while that screen is in use.
- Reminder choices and pending alerts are specific to this installation. Android controls permission, exact scheduling, sound and lock screen visibility. Notification text can reveal personal information. Review lock screen settings before enabling reminders.

## When data can leave the app

- Backups are plain JSON. The Android document picker requests local files. Keep exports in a private folder and check whether another app syncs that folder. Anyone with the file can read it. See [backup and recovery](docs/BACKUP.md).
- Copy places text on the system clipboard. Share sends selected text through the Android chooser. Opening a source link hands the URL to a browser, which may connect to that site.
- Android automatic backup is disabled. The app excludes private data from Android backup and device transfer rules. Keep a separate export before switching devices or uninstalling.

## Removing data

Clearing app storage or uninstalling removes that installation's private data. Delete exported files separately. The new app cannot access or erase accounts, Firestore documents or other copies held by the legacy service.
