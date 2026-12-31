package com.thakkir.shared

import com.thakkir.shared.data.*
import kotlinx.datetime.*
import kotlin.test.*
import kotlin.time.Instant

class PlannerTest {
    private val start = LocalDate(2026, 1, 15)
    private val task = Goal("1", start, start.shift(1), 3, TaskKind.Tasbeeh, true, "ذكر|daily")
    private val base = Practice().put("task/1", task.encode())

    @Test fun dailyRolloverRangeAndUndo() {
        var p = base.advance(task, start.shift(-1), 4)
        assertEquals(base, p)
        repeat(8) { p = p.advance(task, start, 1) }
        assertEquals(3, task.progress(p, start))
        assertEquals(0, task.progress(p, start.shift(1)))
        assertEquals(53L, p.stats(start, 0).points)
        assertEquals(2L, p.advance(task, start, -1).stats(start, 0).points)
        val span = task.copy(daily = false, kind = TaskKind.Quran)
        p = Practice().put("task/1", span.encode()).advance(span, start, 2)
        assertEquals(2, span.progress(p, start.shift(1)))
        assertEquals(10L, p.advance(span, start.shift(1), 1).stats(start.shift(1), 0).points)
        assertTrue(p.put("archived/1", "1").scheduledFor(start).isEmpty())
    }

    @Test fun readingTargetsAndCompletionBoundaries() {
        val plan = Plan(start, 30, 0)
        assertEquals(0, plan.target(start.shift(-1)))
        assertEquals(21, plan.target(start))
        assertEquals(604, plan.target(plan.end))
        val p = base.put("plan", plan.encode())
        assertEquals(p, p.recordPage(604, start.shift(-1)))
        val completed = p.recordPage(604, start).recordPage(604, start)
        assertEquals(1L, completed.count("rounds"))
        assertEquals(0L, completed.recordPage(603, start).count("rounds"))
        assertEquals(2L, completed.put("plan", plan.encode()).recordPage(604, start).count("rounds"))
        assertFails { Plan(start, 0, 605) }
    }

    @Test fun targetsGraceAndActualMosqueStreak() {
        val gap = start.shift(1)
        val today = start.shift(2)
        val p = Practice().put("pace", "Gradual").put("targets", "Fajr")
            .toggle("$start/Fajr/done").toggle("$today/Fajr/done")
        assertEquals(1, p.stats(today, 0).streak)
        assertEquals(2, p.put("rest/$gap", "grace").stats(today, 0).streak)
        assertEquals(2, p.put("rest/$gap", "exempt").stats(today, 0).prayers)
        var full = Practice()
        for (i in 0..6) for (prayer in Prayer.entries) {
            val prefix = "${today.shift(-i)}/$prayer"
            full = full.toggle("$prefix/done").toggle("$prefix/mosque")
        }
        val result = full.stats(today, 0)
        assertEquals(7, result.mosqueBest)
        assertEquals(7, result.fiveBest)
        assertEquals(100, result.health)
        assertEquals(6, full.toggle("$today/Isha/mosque").stats(today, 0).mosqueBest)
        assertEquals(0, full.stats(today.shift(2), 0).streak)
    }

    @Test fun levelsAndOverflow() {
        assertEquals(listOf(0, 1, 1, 2, 2, 3), listOf(49999L, 50000L, 249999L, 250000L, 1999999L, 2000000L).map(::rank))
        assertEquals(Long.MAX_VALUE, base.put("counter/4", "1").stats(start, Long.MAX_VALUE).points)
    }

    @Test fun fastCalendarAndReminders() {
        assertTrue(fasts(start, Lunar(1447, 10, 1)).isEmpty())
        assertTrue(fasts(start, Lunar(1447, 12, 13)).isEmpty())
        assertTrue("white" in fasts(start, Lunar(1447, 7, 13)))
        assertTrue("ashura" in fasts(start, Lunar(1447, 1, 10)))
        assertTrue("arafah" in fasts(start, Lunar(1447, 12, 9)))
        val now = Instant.parse("2026-01-15T05:00:00Z")
        val p = base.put("fast/ramadan", "1").put("event/1", "2026-01-15|12:30|Test")
        val next = p.nextNotices(now, Prompt.entries.toSet()) { Lunar(1447, 9, 1) }
        assertEquals(4, next.size)
        assertEquals(Instant.parse("2026-01-15T07:00:00Z"), next.first().at)
        assertEquals(Instant.parse("2026-01-15T10:30:00Z"), next.single { it.kind == Prompt.Events }.at)
        assertEquals(Instant.parse("2026-01-15T18:00:00Z"), next.single { it.kind == Prompt.Fasting }.at)
        assertTrue(p.nextNotices(now, emptySet()) { null }.isEmpty())
        assertEquals(Instant.parse("2026-01-15T19:00:00Z"),
            p.nextNotices(next.first().at, setOf(Prompt.Tasks)) { null }.single().at)
    }

    @Test fun nativePhaseThreeUpgradeAndSearch() {
        val original = Snapshot(31, Preferences(practice = Practice().put("last", "3:20").toggle("bookmark/3:20")))
        val v2 = original.exportJson().replace("\"version\":3", "\"version\":2")
        assertEquals(original, reviewBackup(v2, original).after)
        assertEquals("الاعمال بالنيات 12", "الأَعْمَالُ بِالنِّيَّاتِ ١٢".searchArabic())
    }

    @Test fun categoryTimesAndLocalAdjustment() {
        val now = Instant.parse("2026-01-15T05:00:00Z")
        val p = base.put("event/1", "2026-01-15|15:00|First")
            .put("event/2", "2026-01-15|15:00|Second")
            .put("adjust", "1").put("fast/ashura", "1")
        val events = p.nextNotices(now, Prompt.entries.toSet()) { date ->
            if (date == start.shift(2)) Lunar(1447, 1, 10) else Lunar(1447, 2, 10)
        }
        assertEquals(1, events.count { it.kind == Prompt.Events })
        assertEquals(Instant.parse("2026-01-15T18:00:00Z"), events.single { it.kind == Prompt.Fasting }.at)
        assertTrue(events.none { it.kind == Prompt.Taraweeh })
        val completed = p.advance(task, start, 3)
        assertEquals(Instant.parse("2026-01-16T07:00:00Z"),
            completed.nextNotices(now, setOf(Prompt.Tasks)) { null }.single().at)
    }

    @Test fun plannerBackupRejectsOrphansAndInvalidRanges() {
        val p = base.advance(task, start, 1).put("plan", Plan(start, 10, 50).encode()).toggle("fav/b1")
            .put("event/2", "2026-01-15|08:45|Test").put("rest/$start", "exempt")
        val snapshot = Snapshot(12, Preferences(practice = p))
        val text = snapshot.exportJson()
        assertEquals(snapshot, reviewBackup(text, snapshot).after)
        for (broken in listOf(text.replace("task/1", "task/5"), text.replace("08:45", "25:10"),
            text.replace("|10|50", "|10|605"), text.replace("exempt", "penalty"))) {
            assertFails { reviewBackup(broken, snapshot) }
        }
    }
}
