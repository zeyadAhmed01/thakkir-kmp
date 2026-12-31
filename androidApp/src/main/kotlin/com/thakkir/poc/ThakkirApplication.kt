package com.thakkir.poc

import android.app.Application
import com.thakkir.shared.AppLanguage
import com.thakkir.shared.data.Preferences
import com.thakkir.shared.data.createSebhaCounter

class ThakkirApplication : Application() {
    internal val quran by lazy { loadQuran(this) }
    internal val planner by lazy { PlannerAlarms(this) }
    internal val books by lazy { readBooks(this) }
    internal val prayers by lazy { PrayerAlarms(this) }
    internal val reminder by lazy { TestReminder(this) }
    internal val initial by lazy {
        AppLanguage.resolve(
            getSharedPreferences("settings", MODE_PRIVATE).getString("language", null),
            resources.configuration.locales[0].language,
        )
    }
    val counter by lazy { createSebhaCounter(this, initial = Preferences(initial)) }
    internal val backups by lazy { BackupFiles(contentResolver, counter) }
}
