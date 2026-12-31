package com.thakkir.shared

import com.thakkir.shared.data.*
import kotlinx.datetime.*
import kotlin.test.*
import kotlin.time.Instant
import kotlin.time.Duration.Companion.minutes

class PracticeTest {
    @Test fun alexandriaPublishedWinterSchedule() {
        // Al-Ahram, January 15 2026, Alexandria.
        val times = cities[1].times(LocalDate(2026, 1, 15))
        times.zip(listOf(327, 730, 901, 1040, 1123)).forEach { (computed, expected) ->
            val minutes = computed.local.hour * 60 + computed.local.minute
            assertTrue(kotlin.math.abs(minutes - expected) <= 2, "${computed.prayer} $minutes vs $expected")
        }
    }

    @Test fun locationsAndBearings() {
        val winter = LocalDate(2026, 1, 15)
        for (city in cities) {
            for (month in 1..12) {
                val date = LocalDate(2026, month, 15)
                val times = city.times(date)
                assertEquals(5, times.size)
                assertEquals(date, times[0].local.date)
                assertEquals(date, prayerDay(times[0].at, city).operationalDate)
                assertEquals(date.minus(1, DateTimeUnit.DAY), prayerDay(times[0].at - 1.minutes, city).operationalDate)
            }
        }
        assertEquals(136.14, cities.first().bearing, 0.1)
        assertEquals(118.99, cities[5].bearing, 0.2)
        assertEquals(58.48, cities.last().bearing, 0.2)
        assertEquals(90.minutes, cities[2].times(winter).let { it.last().at - it[3].at })
        assertFails { cities.first().copy(latitude = Double.NaN) }
        assertFails { cities.first().copy(zoneId = "Earth/Imaginary") }
    }

    @Test fun planReplacesEachAlarmAcrossMidnightAndDst() {
        val city = cities.last()
        for (now in listOf("2026-03-08T06:50:00Z", "2026-11-01T05:59:00Z").map { Instant.parse(it) }) {
            assertTrue(plan(now, city, Alerts()).isEmpty())
            val events = plan(now, city, Alerts(Prayer.entries.toSet() - Prayer.Asr, true, 10, true))
            assertEquals(12, events.distinctBy { it.id }.size)
            assertTrue(events.all { it.at > now && it.prayer != Prayer.Asr })
            assertEquals(10.minutes, events[1].at - events[0].at)
            assertEquals(15.minutes, events[2].at - events[1].at)
            assertTrue(plan(events[1].at, city, Alerts(setOf(Prayer.Fajr))).single().at > events[1].at)
        }
    }

    @Test fun practiceRoundTripsAndRejectsBadData() {
        val practice = Practice(cities[1]).toggle("2026-01-01/Fajr/done").put("last", "2:286")
            .toggle("bookmark/114:6").step("2026-12-31/am/d0", 1).step("2026-12-31/am/d0", 1)
        assertEquals(1, practice.count("2026-12-31/am/d0"))
        val s = Snapshot(42, Preferences(practice = practice))
        assertEquals(s, reviewBackup(s.exportJson(), s).after)
        assertFails { reviewBackup(s.exportJson().replace("2:286", "2:287"), s) }
        assertFails { reviewBackup(s.exportJson().replace("2026-01-01", "2026-02-30"), s) }
        assertEquals("3:9", reviewBackup("""{"quranBookmark":{"surah":3,"ayah":9}}""", s).after.preferences.practice["last"])
        val old = Snapshot(5, Preferences())
        assertEquals(old, reviewBackup(old.exportJson().replace("\"version\":2", "\"version\":1"), s).after)
        assertEquals(6236, chapterSizes.sum())
    }
}
