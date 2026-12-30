package com.thakkir.shared

import kotlinx.datetime.*
import kotlin.test.*
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class CairoPrayersTest {
    private fun at(local: String) = LocalDateTime.parse(local).toInstant(cairoZone)

    // Cairo listings from Al-Ahram. See README for links and observed minute differences.
    @Test fun januaryReference() = reference("2026-01-15", 520, 1204, 1458, 1717, 1839)
    @Test fun julyReference() = reference("2026-07-15", 421, 1301, 1637, 1958, 2129)

    private fun reference(date: String, vararg published: Int) {
        val times = cairoTimes(LocalDate.parse(date))
        assertEquals(Prayer.entries.toList(), times.map { it.prayer })
        val delta = times.mapIndexed { i, entry ->
            val expected = published[i] / 100 * 60 + published[i] % 100
            entry.local.hour * 60 + entry.local.minute - expected
        }
        println("$date ${times.map { it.time }} differences in minutes $delta")
        assertTrue(delta.all { it in -1..1 }, "Investigate Cairo timetable differences $delta")
    }

    @Test fun prayerDateChangesAtFajrNotMidnight() {
        val now = at("2026-01-15T00:30")
        val day = prayerDay(now)
        assertEquals("2026-01-15", day.today.toString())
        assertEquals("2026-01-14", day.operationalDate.toString())
        val fajr = day.times.first().at
        assertEquals(day.operationalDate, prayerDay(fajr - 1.seconds).operationalDate)
        assertEquals(day.today, prayerDay(fajr).operationalDate)
        assertEquals(Prayer.Dhuhr, day.upcoming(fajr).first().prayer)
    }

    @Test fun dstTransitionsUseCairoCalendarDays() {
        for ((date, offset) in listOf(
            "2026-04-23" to 2, "2026-04-24" to 3, "2026-10-29" to 3, "2026-10-30" to 2,
        )) {
            val now = at(date + "T12:00")
            val day = prayerDay(now)
            assertEquals(offset * 3600, cairoZone.offsetAt(now).totalSeconds)
            assertTrue(day.times.all { it.local.date == day.today })
            assertEquals(day.today.plus(1, DateTimeUnit.DAY), day.upcoming(now).last().local.date)
            assertEquals(Prayer.Fajr, day.upcoming(now).last().prayer)
        }
    }

    @Test fun muteAndTimeChangesReplacePreviousPlan() {
        val now = at("2026-01-15T16:00")
        val day = prayerDay(now)
        val before = day.upcoming(now)
        assertEquals(listOf(Prayer.Maghrib, Prayer.Isha, Prayer.Fajr), before.map { it.prayer })
        val after = day.upcoming(now, setOf(Prayer.Isha), 15)
        assertEquals(listOf(Prayer.Maghrib, Prayer.Fajr), after.map { it.prayer })
        assertEquals(before.first().at + 15.minutes, after.first().at)
        assertEquals(after.distinct(), after)
        val night = at("2026-01-15T23:55")
        assertEquals("2026-01-16", day.upcoming(night).single().local.date.toString())
        assertTrue(day.upcoming(night, setOf(Prayer.Fajr)).isEmpty())
    }
}
