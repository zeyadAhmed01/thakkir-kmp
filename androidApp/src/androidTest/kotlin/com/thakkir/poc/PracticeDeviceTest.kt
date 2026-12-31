package com.thakkir.poc

import android.app.NotificationManager
import android.graphics.Bitmap
import androidx.compose.ui.unit.dp
import android.media.MediaPlayer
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
class PracticeDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val app get() = compose.activity.application as ThakkirApplication
    private val args get() = InstrumentationRegistry.getArguments()

    private fun present(tag: String) {
        compose.waitUntil(15000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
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
        File(app.cacheDir, "phase3-$tag.png").outputStream().use {
            check(image.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
    }

    @Test fun corpusAndPlayer() {
        val chapters = loadQuran(app).chapters
        assertEquals(114, chapters.size)
        assertEquals(6236, chapters.sumOf { it.verses.size })
        assertEquals(604, chapters.last().verses.last().page)
        assertEquals("الفاتحة", chapters.first().name)
        assertTrue(runCatching { verifiedAsset(app, "quran-data.xml", "bad") }.isFailure)
        val player = checkNotNull(MediaPlayer.create(app, R.raw.adhan))
        try {
            assertTrue(player.duration in 100000..105000)
            player.setVolume(0f, 0f)
            player.start()
            compose.waitUntil(5000) { player.currentPosition > 100 }
            player.pause()
            assertFalse(player.isPlaying)
        } finally {
            player.release()
        }
    }

    @Test fun prayerDeliveryAndCancellation() {
        assumeTrue(args.getString("notification") == "true")
        // Keep the activity's normal resume reconciliation from replacing our synthetic due time.
        compose.runOnUiThread { compose.activity.setContent {} }
        compose.waitForIdle()
        val alarms = app.prayers
        val old = alarms.config.value
        assumeTrue(old.enabled.isEmpty() && alarms.allowed)
        val prefs = app.getSharedPreferences("prayer_alerts", 0)
        val manager = requireNotNull(app.getSystemService(NotificationManager::class.java))
        val place = cities.first()
        val event = Event(Prayer.Fajr, Signal.PrayerTime, Clock.System.now())
        val key = "due${event.id}"
        fun posted() = manager.activeNotifications.any { it.id == 1000 + event.id }
        try {
            alarms.save(Alerts(setOf(Prayer.Fajr), false, 10, true))
            alarms.reconcile(place, false)
            assertTrue(prefs.getLong(key, 0) > System.currentTimeMillis())
            assertEquals(3, prefs.all.keys.count { it.startsWith("due") })
            alarms.schedule(event.copy(at = Clock.System.now() + kotlin.time.Duration.parse("2s")))
            compose.waitUntil(60000) { posted() && prefs.getLong(key, 0) > System.currentTimeMillis() }
            assertNull(manager.getNotificationChannel("prayer_quiet").sound)
            alarms.save(Alerts(setOf(Prayer.Fajr), true))
            alarms.reconcile(place, false)
            assertTrue(manager.getNotificationChannel("prayer_adhan").sound.toString().endsWith("/raw/adhan"))
            assertEquals(1, prefs.all.keys.count { it.startsWith("due") })
        } finally {
            alarms.save(old)
            alarms.reconcile(place, false)
            manager.cancel(1000 + event.id)
        }
        assertFalse(prefs.all.keys.any { it.startsWith("due") })
    }

    @Test fun offlineWorshipAndRestore() {
        val name = "practice-${UUID.randomUUID()}.db"
        val context = app
        val library = loadQuran(context)
        val store = createSebhaCounter(context, name, Preferences(AppLanguage.Arabic))
        fun practice() = store.snapshot().preferences.practice
        fun expect(test: (Practice) -> Boolean) = compose.waitUntil(12000) { test(practice()) }
        try {
            compose.waitUntil(15000) { store.state.value is CounterState.Ready }
            compose.runOnUiThread {
                compose.activity.setContent {
                    var route by remember { mutableStateOf(Destination.Prayers) }
                    var alerts by remember { mutableStateOf(Alerts()) }
                    ThakkirApp(AppLanguage.Arabic, store, false, {}, route, { route = it },
                        notificationsAllowed = true, device = Device(library, alerts, { alerts = it }),
                        onLanguageChange = store::language)
                }
            }
            compose.waitForIdle()
            tap("place")
            tap("city1")
            expect { it.place == cities[1] }
            tap("place")
            tap("city0")
            expect { it.place == cities.first() }
            tap("qibla")
            present("compassMode")
            compose.onNodeWithTag("compassMode").assertTextEquals("توجيه يدوي")
            picture("qibla", true)
            tap("closePage")
            tap("alerts")
            tap("notifyFajr")
            tap("lead10")
            tap("iqamah")
            tap("adhan")
            picture("alerts", true)
            tap("muteAll")
            tap("closePage")
            tap("log")
            tap("Fajr/done")
            tap("Fajr/home")
            tap("Fajr/mosque")
            tap("Fajr/sunnah")
            tap("Fajr/adhkar")
            tap("Fajr/makeup")
            tap("day/fast")
            expect { p -> p.entries.size == 6 && p.entries.keys.none { it.endsWith("/home") } }
            picture("log", true)
            tap("previousDay")
            tap("Fajr/done")
            expect { it.entries.size == 7 }
            tap("Fajr/done")
            expect { it.entries.size == 6 }
            tap("today")
            tap("closePage")
            present("place")
            picture("prayer")
            tap("adhkar")
            tap("dhikr1")
            expect { p -> p.entries.keys.any { it.endsWith("/am/d1") } }
            picture("adhkar")
            tap("grouppm")
            tap("dhikr1")
            tap("groupFajr")
            repeat(4) { tap("dhikr1") }
            expect { p -> p.entries.any { it.key.endsWith("/Fajr/d1") && it.value == "3" } }
            tap("groupcustom")
            tap("newDhikr")
            present("newText")
            compose.onNodeWithTag("newText").performTextReplacement("ذكر")
            tap("addNew")
            tap("dhikr19")
            expect { p -> p.entries.keys.any { it.endsWith("/custom/d19") } }
            tap("navSebha")
            tap("chooseBeads")
            tap("bead4")
            expect { it.selected == "4" }
            repeat(5) { tap("increment") }
            expect { it.count("counter/4") == 5L }
            tap("chooseBeads")
            tap("newDhikr")
            present("newText")
            compose.onNodeWithTag("newText").performTextReplacement("الحمد لله")
            tap("addNew")
            expect { it.selected == "20" }
            tap("increment")
            expect { it.count("counter/20") == 1L }
            assertEquals(0L, store.snapshot().count)
            tap("quran")
            present("search")
            picture("quran")
            compose.onNodeWithTag("search").performTextReplacement("٢:٢٥٥")
            tap("surah2:255")
            present("verse2:255")
            compose.onNodeWithTag("verse2:255").assertTextEquals(library.chapters[1].verses[254].text)
            picture("reader", true)
            val labeled = SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.ContentDescription)
            for (id in listOf("larger", "smaller")) {
                compose.onNodeWithTag(id).assert(labeled).assertHasClickAction()
                    .assertWidthIsAtLeast(48.dp)
                    .assertHeightIsAtLeast(48.dp)
            }
            tap("larger")
            tap("smaller")
            compose.onNodeWithTag("bookmark2:255").performScrollTo().performClick()
            tap("read2:255")
            expect { it["bookmark/2:255"] != null && it["read/2:255"] != null }
            tap("closePage")
            tap("bookmarks")
            tap("surah2:255")
            tap("closePage")
            tap("resume")
            present("verse2:255")
            compose.onNodeWithTag("verse2:255").assertExists()
            tap("closePage")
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
}
