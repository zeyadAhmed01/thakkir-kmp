package com.thakkir.shared

import kotlinx.datetime.*

data class Lunar(val year: Int, val month: Int, val day: Int)
data class Saying(val id: String, val section: Int, val text: String)
data class Books(val bukhari: List<Saying>, val muslim: List<Saying>)
enum class Prompt { Tasks, Events, Fasting, Taraweeh }
data class PlannerDevice(
    val lunar: (LocalDate) -> Lunar? = { null },
    val prompts: Set<Prompt> = emptySet(),
    val reminders: (Set<Prompt>) -> Unit = {},
    val loadBooks: suspend () -> Books? = { null },
    val share: (String) -> Unit = {},
    val copyText: (String) -> Unit = {},
    val failed: Boolean = false,
)

internal fun LocalDate.shift(n: Int) = plus(n, DateTimeUnit.DAY)
internal fun String.asciiDigits() = map { it.digitToIntOrNull()?.digitToChar() ?: it }.joinToString("")
internal fun dateOf(text: String): LocalDate = LocalDate.parse(text).also {
    require(it.year in 1900..2199 && it.toString() == text)
}

internal enum class TaskKind { General, Tasbeeh, Quran, Adhkar }
internal data class Goal(
    val id: String, val start: LocalDate, val end: LocalDate, val target: Int, val kind: TaskKind,
    val daily: Boolean, val title: String,
) {
    init {
        require(start <= end && target in 1..999999 && title.isNotBlank() && title.length <= 100)
    }

    fun encode() = listOf(start, end, target, kind, daily, title).joinToString("|")
    fun active(day: LocalDate) = day in start..end
    fun key(day: LocalDate) = "work/$id/" + if (daily) day.toString() else "range"
    fun progress(p: Practice, day: LocalDate) = p.count(key(day)).toInt()

    companion object {
        fun decode(id: String, data: String): Goal {
            val v = data.split('|', limit = 6)
            return Goal(id, dateOf(v[0]), dateOf(v[1]), v[2].toInt(), TaskKind.valueOf(v[3]),
                v[4].toBooleanStrict(), v[5])
        }
    }
}

internal fun Practice.goals() = entries.filterKeys { it.startsWith("task/") }
    .map { Goal.decode(it.key.substringAfter('/'), it.value) }

internal fun Practice.advance(goal: Goal, day: LocalDate, delta: Int): Practice {
    if (!goal.active(day) || this["task/${goal.id}"] != goal.encode()) return this
    val n = (goal.progress(this, day).toLong() + delta).coerceIn(0, goal.target.toLong())
    return put(goal.key(day), if (n == 0L) null else n.toString())
}

internal data class Plan(val start: LocalDate, val days: Int, val page: Int) {
    init { require(days in 1..604 && page in 0..604) }
    val end get() = start.shift(days - 1)
    fun target(day: LocalDate) = ((start.daysUntil(day) + 1).coerceIn(0, days) * 604 + days - 1) / days
    fun encode() = "$start|$days|$page"
    companion object {
        fun parse(value: String): Plan {
            val parts = value.split('|')
            require(parts.size == 3)
            return Plan(dateOf(parts[0]), parts[1].toInt(), parts[2].toInt())
        }
    }
}

internal val Practice.plan get() = this["plan"]?.let(Plan::parse)
internal fun Practice.recordPage(page: Int, day: LocalDate): Practice {
    val old = plan ?: return this
    if (day < old.start || page !in 0..604 || old.page == page) return this
    val next = put("plan", old.copy(page = page).encode())
    val delta = (if (page == 604) 1 else 0) - (if (old.page == 604) 1 else 0)
    return if (delta == 0) next else next.put("rounds", (count("rounds") + delta).coerceAtLeast(0).toString())
}

internal fun Books.items(collection: String) = if (collection == "b") bukhari else muslim
internal fun String.searchArabic() = buildString(length) {
    for (c in this@searchArabic) when (c) {
        in 'ً'..'ْ', 'ٰ', 'ـ', '\u200f' -> continue
        'إ','أ','آ','ٱ' -> append('ا')
        'ى' -> append('ي')
        else -> append(c.digitToIntOrNull()?.digitToChar() ?: c.lowercaseChar())
    }
}

internal val fastOptions = listOf("white", "weekly", "ashura", "arafah", "ramadan")
internal fun Practice.lunar(day: LocalDate, convert: (LocalDate) -> Lunar?) =
    convert(day.shift(count("adjust").toInt()))

internal fun fasts(day: LocalDate, h: Lunar): List<String> = buildList {
    if (h.month == 10 && h.day == 1 || h.month == 12 && h.day in 10..13) return@buildList
    if (h.month == 9) {
        add("ramadan")
        return@buildList
    }
    if (h.day in 13..15) add("white")
    if (day.dayOfWeek in listOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY)) add("weekly")
    if (h.month == 1 && h.day == 10) add("ashura")
    if (h.month == 12 && h.day == 9) add("arafah")
}

internal data class Occasion(val id: String, val day: LocalDate, val time: LocalTime, val title: String) {
    init { require(title.isNotBlank() && title.length <= 100 && time.second == 0 && time.nanosecond == 0) }
    fun encode() = "$day|$time|$title"
    companion object {
        fun parse(id: String, value: String): Occasion {
            val v = value.split('|', limit = 3)
            require(v[1].length == 5)
            return Occasion(id, dateOf(v[0]), LocalTime.parse(v[1]), v[2])
        }
    }
}
internal fun Practice.events() = entries.filterKeys { it.startsWith("event/") }
    .map { Occasion.parse(it.key.substringAfter('/'), it.value) }.sortedWith(compareBy({ it.day }, { it.time }))

internal enum class Pace { Regular, Gradual, Recovery }
internal val Practice.pace get() = this["pace"]?.let(Pace::valueOf) ?: Pace.Regular
internal fun Practice.targets() = when (pace) {
    Pace.Regular -> Prayer.entries.toList()
    else -> Prayer.entries.filter { it.name in (this["targets"] ?: "Fajr").split(',') }
}

internal fun Practice.met(day: LocalDate) = targets().all { this["$day/$it/done"] != null }

internal fun Practice.scheduledFor(day: LocalDate) = goals().filter {
    it.active(day) && this["archived/${it.id}"] == null && it.progress(this, day) < it.target
}

private val idPattern = Regex("[1-9][0-9]{0,17}")
internal fun validPlanner(key: String, value: String, all: Map<String, String>): Boolean {
    val id = key.substringAfter('/')
    return when {
        key == "plan" -> Plan.parse(value).page < 604 || (all["rounds"]?.toInt() ?: 0) > 0
        key == "rounds" -> value.toLong() in 0..999999999
        key == "adjust" -> value.toInt() in -2..2
        key == "pace" -> Pace.entries.any { it.name == value }
        key == "targets" -> value.split(',').let { list ->
            list.size in 1..5 && list.distinct() == list && list.all { name -> Prayer.entries.any { it.name == name } }
        }
        key == "voluntary" -> value in listOf("witr", "duha", "night", "none")
        key == "missed" -> value.toInt() in 0..999999
        key == "made" -> value.toInt() in 0..(all["missed"]?.toInt() ?: 0)
        key.startsWith("fast/") -> id in fastOptions && value == "1"
        key.startsWith("event/") -> id.matches(idPattern) && Occasion.parse(id, value).encode() == value
        key.startsWith("task/") -> id.matches(idPattern) && Goal.decode(id, value).encode() == value
        key.startsWith("archived/") -> "task/$id" in all && value == "1"
        key.startsWith("work/") -> {
            val task = id.substringBefore('/')
            val goal = Goal.decode(task, all.getValue("task/$task"))
            val day = if (goal.daily) dateOf(id.substringAfter('/')) else goal.start
            goal.active(day) && goal.key(day) == key && value.toInt() in 1..goal.target
        }
        key.startsWith("rest/") -> dateOf(id).year > 0 && value in listOf("grace", "exempt")
        key.startsWith("fav/") -> id.matches(Regex("""[bm][0-9]{1,5}(\.[0-9]{1,3})?|q[0-9]{1,3}:[0-9]{1,3}""")) && value == "1"
        else -> false
    }
}

internal fun safeSum(a: Long, b: Long) = if (a > Long.MAX_VALUE - b) Long.MAX_VALUE else a + b
internal data class Stats(
    val prayers: Int, val mosque: Int, val fasts: Int, val completed: Int, val beads: Long,
    val verses: Int, val points: Long, val streak: Int, val best: Int, val mosqueBest: Int,
    val fiveBest: Int, val health: Int, val rounds: Long, val makeup: Int,
)

internal fun rank(points: Long) = when {
    points >= 2000000 -> 3
    points >= 250000 -> 2
    points >= 50000 -> 1
    else -> 0
}

internal fun Practice.stats(day: LocalDate, base: Long): Stats {
    val days = entries.keys.mapNotNull { key ->
        val prefix = key.substringBefore('/')
        if (prefix.length == 10 && prefix[4] == '-') LocalDate.parse(prefix).takeIf { it <= day } else null
    }.distinct().sorted()
    val logged = days.sumOf { d -> Prayer.entries.count { this["$d/$it/done"] != null } }
    fun mosque(d: LocalDate) = Prayer.entries.count { this["$d/$it/done"] != null && this["$d/$it/mosque"] != null }
    val target = targets()
    val pauses = entries.keys.filter { it.startsWith("rest/") }.map { dateOf(it.substringAfter('/')) }.filter { it <= day }
    fun runs(kind: Int): Pair<Int, Int> {
        var best = 0
        var current = 0
        var last: LocalDate? = null
        for (d in (if (kind == 0) (days + pauses).distinct().sorted() else days)) {
            val success = when (kind) {
                1 -> mosque(d) == 5
                2 -> Prayer.entries.all { this["$d/$it/done"] != null }
                else -> target.all { this["$d/$it/done"] != null }
            }
            if (!success && !(kind == 0 && this["rest/$d"] != null)) continue
            if (last?.shift(1) != d) current = 0
            if (success) current++
            last = d
            best = maxOf(best, current)
        }
        return (if (last == day || last == day.shift(-1)) current else 0) to best
    }
    var points = logged * 10L
    val goals = goals().associateBy { it.id }
    var done = 0
    var beads = entries.filterKeys { it.startsWith("counter/") }.values.fold(base) { n, v -> safeSum(n, v.toLong()) }
    for ((key, v) in entries) {
        if (key.startsWith("work/")) {
            val goal = goals.getValue(key.split('/')[1])
            if (goal.kind == TaskKind.Tasbeeh) beads = safeSum(beads, v.toLong())
            if (goal.target == v.toInt()) {
                done++
                points += if (goal.kind == TaskKind.Tasbeeh) 50 else 10
            }
        }
        if (key.endsWith("/day/duha") || key.endsWith("/day/night") || key.endsWith("/day/witr")) points += 10
    }
    val runs = runs(0)
    val eligible = (0..6).map { day.shift(-it) }.filterNot { this["rest/$it"] != null }
    val reached = eligible.sumOf { d -> target.count { this["$d/$it/done"] != null } }
    val health = reached * 100 / maxOf(1, eligible.size * target.size)
    return Stats(logged, days.sumOf { mosque(it) }, days.count { this["$it/day/fast"] != null },
        done, beads, entries.keys.count { it.startsWith("read/") }, safeSum(points, beads), runs.first, runs.second,
        runs(1).second, runs(2).second, health, count("rounds"),
        entries.keys.count { it.endsWith("/makeup") } + count("made").toInt())
}
