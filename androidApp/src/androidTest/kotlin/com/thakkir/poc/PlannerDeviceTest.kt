package com.thakkir.poc

import android.app.NotificationManager
import android.graphics.Bitmap
import android.content.Intent
import kotlinx.datetime.LocalDate
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.thakkir.shared.*
import com.thakkir.shared.data.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID
import kotlin.time.Clock

@RunWith(AndroidJUnit4::class)
class PlannerDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val app get() = compose.activity.application as ThakkirApplication
    private val args get() = InstrumentationRegistry.getArguments()

    private fun present(tag: String) {
        try {
            compose.waitUntil(16000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
        } catch (failure: Throwable) {
            throw AssertionError("Missing $tag", failure)
        }
    }

    private fun tap(tag: String) {
        present(tag)
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
    }

    private fun picture(tag: String, dialog: Boolean = false) {
        if (args.getString("capture") != "true") return
        if (dialog) compose.waitUntil(10000) { compose.onAllNodes(isDialog()).fetchSemanticsNodes().size == 1 }
        compose.waitForIdle()
        val root = if (dialog) compose.onNode(isDialog()) else compose.onRoot()
        val image = root.captureToImage().asAndroidBitmap()
        File(app.cacheDir, "phase4-$tag.png").outputStream().use {
            check(image.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
    }

    @Test fun calendarAndCorpus() {
        assertEquals(Lunar(1446, 9, 1), lunarDate(LocalDate(2025, 3, 1)))
        assertEquals(Lunar(1446, 10, 1), lunarDate(LocalDate(2025, 3, 30)))
        val books = app.books
        assertEquals(7580, books.bukhari.size)
        assertEquals(7360, books.muslim.size)
        assertEquals(106, books.bukhari.count { it.section == 80 })
        assertEquals(124, books.muslim.count { it.section == 48 })
        assertTrue(books.bukhari.first().text.contains("الْحُمَيْدِيُّ"))
        assertEquals(books.muslim.size, books.muslim.distinctBy { it.id }.size)
        assertTrue(runCatching { verifiedAsset(app, "bukhari0.txt", "wrong") }.isFailure)
    }

    @Test fun eventDeliveryRescheduleAndMute() {
        assumeTrue(args.getString("notification") == "true")
        val context = app
        val alarms = app.planner
        val before = alarms.enabled.value
        val manager = requireNotNull(context.getSystemService(NotificationManager::class.java))
        assumeTrue(manager.areNotificationsEnabled() && before.isEmpty())
        compose.runOnUiThread { compose.activity.setContent {} }
        compose.waitForIdle()
        val prefs = context.getSharedPreferences("planner_alerts", 0)
        val kind = Prompt.Events
        val now = java.time.ZonedDateTime.now(java.time.ZoneId.of("Africa/Cairo")).withSecond(0).withNano(0)
        val due = now.toInstant().toEpochMilli()
        val day = now.toLocalDate()
        val data = Practice().put("event/1", "$day|${now.toLocalTime()}|Sample")
            .put("event/2", "${day.plusDays(1)}|09:00|Sample")
        val job = Intent(context, PlannerReceiver::class.java).putExtra("kind", kind.name).putExtra("due", due)
        val id = 700 + kind.ordinal
        try {
            alarms.save(setOf(kind))
            alarms.reconcile(data, false)
            val tomorrow = prefs.getLong("dueEvents", 0)
            assertTrue(tomorrow > System.currentTimeMillis())
            prefs.edit().putLong("dueEvents", due).apply()
            alarms.reconcile(data, false, job)
            compose.waitUntil(10000) { manager.activeNotifications.any { it.id == id } }
            assertEquals(tomorrow, prefs.getLong("dueEvents", 0))
            assertNull(manager.getNotificationChannel("daily_plans").sound)
            alarms.reconcile(data, false, job)
            assertEquals(tomorrow, prefs.getLong("dueEvents", 0))
        } finally {
            alarms.save(before)
            alarms.reconcile(data, false)
            manager.cancel(id)
        }
        assertFalse(prefs.contains("dueEvents"))
    }

    private fun input(tag: String, text: String) {
        present(tag)
        compose.onNodeWithTag(tag).performTextReplacement(text)
    }

    private fun session(language: AppLanguage, test: (SebhaCounter) -> Unit) {
        val context = app
        val name = "planner-${UUID.randomUUID()}.db"
        val store = createSebhaCounter(context, name, Preferences(language))
        val library = loadQuran(context)
        try {
            compose.waitUntil(15000) { store.state.value is CounterState.Ready }
            compose.runOnUiThread {
                compose.activity.setContent {
                    var route by remember { mutableStateOf(Destination.More) }
                    var prompts by remember { mutableStateOf(emptySet<Prompt>()) }
                    val device = Device(library = library, planner = PlannerDevice(
                        ::lunarDate, prompts, { prompts = it }, { context.books },
                        { shared = it }, { copied = it }))
                    ThakkirApp(language, store, false, {}, route, { route = it },
                        notificationsAllowed = true, device = device, onLanguageChange = store::language)
                }
            }
            test(store)
            val saved = store.snapshot()
            assertEquals(saved, reviewBackup(saved.exportJson(), saved).after)
            runBlocking { store.close() }
            val reopened = createSebhaCounter(context, name)
            try {
                compose.waitUntil(15000) { reopened.state.value is CounterState.Ready }
                assertEquals(saved, reopened.snapshot())
            } finally {
                runBlocking { reopened.close() }
            }
        } finally {
            runBlocking { store.close() }
            context.deleteDatabase(name)
            context.getDatabasePath("$name.lck").delete()
        }
    }
    private var copied = ""
    private var shared = ""

    @Test fun booksSearchAndSave() = session(AppLanguage.Arabic) { store ->
        fun p() = store.snapshot().preferences.practice
        tap("areaHadith")
        present("textb1")
        picture("hadith", true)
        input("lookup", "الاعمال بالنيات")
        present("textb1")
        compose.waitUntil(15000) { compose.onAllNodesWithTag("textb2").fetchSemanticsNodes().isEmpty() }
        input("lookup", "١")
        tap("textb1")
        tap("favorite")
        compose.waitUntil(10000) { p()["fav/b1"] != null }
        tap("copyPassage")
        tap("sharePassage")
        assertTrue(copied.isNotBlank())
        assertEquals(copied, shared)
        picture("saying", true)
        tap("closePage")
        tap("favorites")
        present("textb1")
        tap("favorites")
        tap("bookm")
        present("textm3")
        tap("closePage")
        tap("areaDua")
        tap("textq2:127")
        tap("favorite")
        compose.waitUntil(10000) { p()["fav/q2:127"] != null }
        tap("closePage")
        tap("bookb")
        present("textb6304")
        tap("bookm")
        present("textm6805")
        picture("dua", true)
        tap("closePage")
    }

    @Test fun calendarTasksReadingAndProgress() = session(AppLanguage.Arabic) { store ->
        fun p() = store.snapshot().preferences.practice
        fun expect(test: (Practice) -> Boolean) = compose.waitUntil(12000) { test(p()) }
        present("more")
        picture("more")
        tap("areaCalendar")
        tap("nextMonth")
        tap("prevMonth")
        input("dateJump", "2025-03-01")
        tap("goDate")
        present("date2025-03-01")
        // Date jumps clear keyboard focus and scroll back to the month header asynchronously.
        compose.waitUntil(10000) { compose.onNodeWithTag("prevMonth").isDisplayed() }
        compose.onNodeWithTag("prevMonth").assertIsDisplayed()
        picture("calendar", true)
        tap("adjust1")
        expect { it.count("adjust") == 1L }
        tap("adjust0")
        tap("addEvent")
        input("eventName", "موعد")
        input("eventTime", "13:45")
        tap("saveEvent")
        expect { it.entries.values.any { v -> v == "2025-03-01|13:45|موعد" } }
        val event = p().entries.keys.single { it.startsWith("event/") }.substringAfter('/')
        tap("delete$event")
        tap("delete$event")
        expect { it["event/$event"] == null }
        tap("closePage")
        tap("areaReminders")
        tap("fastwhite")
        for (kind in Prompt.entries) tap("prompt$kind")
        picture("reminders", true)
        tap("mutePlanner")
        tap("closePage")
        tap("areaTasks")
        tap("addTask")
        input("taskTitle", "ذكر")
        input("taskTarget", "٣")
        tap("typeTasbeeh")
        tap("saveTask")
        expect { it.entries.keys.any { key -> key.startsWith("task/") } }
        val id = p().entries.keys.single { it.startsWith("task/") }.substringAfter('/')
        tap("advance$id")
        tap("finish$id")
        expect { it.entries.any { (k,v) -> k.startsWith("work/$id/") && v == "3" } }
        picture("tasks", true)
        tap("undo$id")
        tap("archive$id")
        expect { it["archived/$id"] != null }
        tap("allTasks")
        tap("archive$id")
        expect { it["archived/$id"] == null }
        tap("closePage")
        tap("navSebha")
        tap("chooseBeads")
        tap("advance$id")
        expect { it.entries.any { (k,v) -> k.startsWith("work/$id/") && v == "3" } }
        tap("closePage")
        tap("more")
        tap("areaKhatmah")
        tap("days30")
        tap("startPlan")
        tap("readPlan")
        present("verse1:1")
        tap("closePage")
        tap("finishPages")
        expect { it["plan"]?.endsWith("|21") == true }
        picture("plan", true)
        input("lastPage", "604")
        tap("record")
        expect { it.count("rounds") == 1L }
        tap("newPlan")
        tap("days7")
        tap("startPlan")
        expect { it["plan"]?.endsWith("|7|0") == true && it.count("rounds") == 1L }
        tap("closePage")
        tap("areaBadges")
        present("badge3-1")
        compose.onNodeWithTag("badge3-1").assertTextContains("◆", substring = true)
        tap("closePage")
    }

    @Test fun journeyStatsAndRecovery() = session(AppLanguage.English) { store ->
        fun expect(test: (Practice) -> Boolean) = compose.waitUntil(10000) { test(store.snapshot().preferences.practice) }
        present("more")
        picture("english")
        tap("areaJourney")
        tap("paceGradual")
        tap("targetDhuhr")
        expect { it["targets"] == "Fajr,Dhuhr" }
        tap("checkFajr")
        tap("checkDhuhr")
        tap("paceRecovery")
        picture("journey", true)
        tap("journeyPrev")
        tap("grace")
        expect { it.entries.containsValue("grace") }
        tap("exempt")
        expect { it.entries.containsValue("exempt") }
        tap("journeyToday")
        tap("volwitr")
        tap("volDone")
        input("missed", "4")
        tap("saveMissed")
        tap("makeupPlus")
        tap("makeupPlus")
        tap("makeupMinus")
        expect { it.count("made") == 1L }
        tap("closePage")
        tap("areaStatistics")
        tap("priorWeek")
        tap("currentWeek")
        picture("statistics", true)
        tap("closePage")
        tap("areaBadges")
        present("badge0-30")
        picture("badges", true)
        tap("closePage")
    }
}
