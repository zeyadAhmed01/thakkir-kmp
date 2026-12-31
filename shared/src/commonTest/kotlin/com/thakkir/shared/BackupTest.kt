package com.thakkir.shared

import com.thakkir.shared.data.*
import kotlin.test.*

class BackupTest {
    private val original = Snapshot(27, Preferences(AppLanguage.Arabic, Theme.System, true))
    private val legacy = """{"theme":"dark","sebhaProgress":{"3":14,"7":98},"tasks":[],"points":18}"""

    @Test fun mapsMatchingDhikrAndRetainsHistory() {
        for (json in listOf(legacy, """{"version":2,"data":$legacy}""", """{"state":$legacy,"version":2}""")) {
            val result = reviewBackup(json, original)
            assertEquals(Source.Web, result.source)
            assertEquals(original, result.before)
            assertEquals(14L, result.after.count)
            assertEquals(Preferences(AppLanguage.Arabic, Theme.Dark, true,
                Practice().put("counter/7", "98")), result.after.preferences)
            assertEquals(json, result.after.legacy)
            assertEquals(result.after, reviewBackup(result.after.exportJson(), original).after)
        }
    }

    @Test fun missingCounterDoesNotClearLiveTotal() {
        val review = reviewBackup("""{"sebhaProgress":{"5":123}}""", original)
        assertEquals(original.count, review.after.count)
        assertEquals(original.preferences.copy(practice = Practice().put("counter/5", "123")), review.after.preferences)
    }

    @Test fun preservesFullWidthCounters() {
        val saved = Snapshot(Long.MAX_VALUE, Preferences())
        assertEquals(saved, reviewBackup(saved.exportJson(), original).after)
    }

    @Test fun rejectsAmbiguousAndBrokenDocuments() {
        for (bad in listOf("", "[]", "{}", "null", "not json",
            """{"version":8,"data":$legacy}""",
            """{"version":2,"data":$legacy,"state":$legacy}""",
            """{"tasks":[{}]}""", """{"tasks":false}""",
            """{"sebhaProgress":{"3":-1}}""", """{"sebhaProgress":{"3":"4"}}""",
            """{"sebhaProgress":{"3":1,"3":2}}""", """{"sebhaProgress":{"3":99999999999999999999}}""",
            """{"sebhaProgress":{"3":1.2}}""", """{"history":[],"theme":"blue"}""",
            """{"quranBookmark":{"surah":115,"ayah":1}}""",
            original.exportJson().replace("largeText", "invalid"),
            original.exportJson().replace("\"ar\"", "\"xx\""),
            original.exportJson().replace("true", "null"),
            original.exportJson().replace("\"count\":27", "\"count\":-3"),
            "[".repeat(65) + "]".repeat(65), " ".repeat(MAX_BACKUP_BYTES + 1),
        )) assertFails { reviewBackup(bad, original) }
    }
}
