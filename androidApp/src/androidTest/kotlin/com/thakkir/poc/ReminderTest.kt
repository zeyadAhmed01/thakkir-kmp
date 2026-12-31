package com.thakkir.poc

import android.app.NotificationManager
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// Explicit opt-in only. Run against a fresh development reminder with no outstanding alarm.
@RunWith(AndroidJUnit4::class)
class ReminderTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun rescheduleCancelAndPostOneNotification() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("notification") == "true")
        val context = compose.activity.applicationContext
        val prefs = context.getSharedPreferences("test_reminder", 0)
        val manager = requireNotNull(context.getSystemService(NotificationManager::class.java))
        val initialDelay = prefs.getInt("delay", 10)
        fun due() = prefs.getLong("due", 0)
        fun active() = manager.activeNotifications.filter { it.id == 101 }
        fun tap(tag: String) { compose.onNodeWithTag(tag).performScrollTo().performClick() }
        check(due() == 0L && !prefs.getBoolean("muted", false))
        check(manager.areNotificationsEnabled())
        compose.waitUntil(15000) { compose.onAllNodesWithTag("prayers").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("prayers").performClick()
        if (active().isNotEmpty()) {
            tap("mute")
            tap("unmute")
            compose.waitUntil(5000) { active().isEmpty() }
        }
        tap("delay60")
        tap("send")
        val original = due()
        assertTrue(original > System.currentTimeMillis() + 45000)
        tap("delay10")
        assertTrue(due() > 0 && due() < original - 40000)
        tap("mute")
        assertEquals(0L, due())
        assertTrue(prefs.getBoolean("muted", false))
        tap("unmute")
        assertEquals(0L, due())
        val requested = System.currentTimeMillis()
        tap("send")
        val scheduled = due()
        assertTrue(scheduled >= requested + 10000)
        // Stop the activity while keeping the process alive. This is not a forced Doze test.
        val scenario = compose.activityRule.scenario
        try {
            scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
            val deadline = android.os.SystemClock.elapsedRealtime() + 30000
            while (active().isEmpty() && android.os.SystemClock.elapsedRealtime() < deadline) {
                Thread.sleep(200)
            }
            assertEquals(androidx.lifecycle.Lifecycle.State.CREATED, scenario.state)
            assertEquals(1, active().size)
            assertEquals("thakkir_local_test", active().single().notification.channelId)
        } finally {
            scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
            manager.cancel(101)
        }
        assertTrue(System.currentTimeMillis() >= scheduled)
        assertEquals(0L, due())
        println("One test notification posted on thakkir_local_test")
        tap("delay$initialDelay")
    }
}
