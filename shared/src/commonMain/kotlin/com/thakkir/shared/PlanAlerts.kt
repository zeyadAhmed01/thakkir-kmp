package com.thakkir.shared

import kotlinx.datetime.*
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

data class Notice(val kind: Prompt, val at: Instant)

fun Practice.reminderData() = copy(entries = entries.filterKeys {
    it.startsWith("task/") || it.startsWith("work/") || it.startsWith("archived/") ||
        it.startsWith("event/") || it.startsWith("fast/") || it == "adjust"
})

// One pending delivery per category. Group events sharing a minute and avoid private titles on the lock screen.
fun Practice.nextNotices(now: Instant, enabled: Set<Prompt>, lunar: (LocalDate) -> Lunar?): List<Notice> {
    if (enabled.isEmpty()) return emptyList()
    val zone = place.zone
    val today = now.toLocalDateTime(zone).date
    fun at(day: LocalDate, time: LocalTime) = LocalDateTime(day, time).toInstant(zone)
    val next = mutableMapOf<Prompt, Instant>()
    fun add(kind: Prompt, time: Instant) {
        if (time > now && (next[kind] == null || time < next.getValue(kind))) next[kind] = time
    }
    if (Prompt.Events in enabled) events().forEach { add(Prompt.Events, at(it.day, it.time)) }
    if (Prompt.Tasks in enabled) {
        for (goal in goals()) {
            if (this["archived/${goal.id}"] != null || goal.end < today) continue
            var d = maxOf(goal.start, today)
            while (d <= goal.end) {
                if (goal.progress(this, d) < goal.target) {
                    val evening = at(d, LocalTime(21, 0))
                    if (evening > now) {
                        add(Prompt.Tasks, at(d, LocalTime(9, 0)))
                        add(Prompt.Tasks, evening)
                        break
                    }
                } else if (!goal.daily) break
                d = d.shift(1)
            }
        }
    }
    val fast = Prompt.Fasting in enabled && fastOptions.any { this["fast/$it"] != null }
    val taraweeh = Prompt.Taraweeh in enabled
    for (i in -1..370) {
        if ((!fast || Prompt.Fasting in next) && (!taraweeh || Prompt.Taraweeh in next)) break
        val d = today.shift(i)
        val tomorrow = d.shift(1)
        val h = this.lunar(tomorrow, lunar) ?: continue
        if (fast && Prompt.Fasting !in next && fasts(tomorrow, h).any { this["fast/$it"] != null }) {
            add(Prompt.Fasting, at(d, LocalTime(20, 0)))
        }
        if (taraweeh && h.month == 9 && Prompt.Taraweeh !in next) {
            add(Prompt.Taraweeh, place.times(d).last().at + 45.minutes)
        }
    }
    return next.map { Notice(it.key, it.value) }.sortedBy { it.at }
}
