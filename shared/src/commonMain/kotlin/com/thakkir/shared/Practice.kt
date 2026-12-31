package com.thakkir.shared

import kotlinx.serialization.json.*
import kotlinx.datetime.*
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

data class Verse(val text: String, val page: Int)
data class Surah(val name: String, val latin: String, val verses: List<Verse>)
sealed interface Library {
    data object Loading : Library
    data object Error : Library
    data class Loaded(val chapters: List<Surah>) : Library
}

// Validate references before loading the bundled Tanzil metadata.
val chapterSizes = listOf(
    7, 286, 200, 176, 120, 165, 206, 75, 129, 109, 123, 111, 43, 52, 99,
    128, 111, 110, 98, 135, 112, 78, 118, 64, 77, 227, 93, 88, 69, 60,
    34, 30, 73, 54, 45, 83, 182, 88, 75, 85, 54, 53, 89, 59, 37,
    35, 38, 29, 18, 45, 60, 49, 62, 55, 78, 96, 29, 22, 24, 13,
    14, 11, 11, 18, 12, 12, 30, 52, 52, 44, 28, 28, 20, 56, 40,
    31, 50, 40, 46, 42, 29, 19, 36, 25, 22, 17, 19, 26, 30, 20,
    15, 21, 11, 8, 8, 19, 5, 8, 8, 11, 11, 8, 3, 9, 5,
    4, 7, 3, 6, 3, 5, 4, 5, 6,
)

fun validRef(ref: String): Boolean {
    val pair = ref.split(':')
    val s = pair.first().toIntOrNull() ?: return false
    val a = pair.last().toIntOrNull() ?: return false
    return ref == "$s:$a" && s in 1..114 && a in 1..chapterSizes[s - 1]
}

data class Practice(val place: Place = cities.first(), val entries: Map<String, String> = emptyMap()) {
    operator fun get(key: String) = entries[key]
    fun count(key: String) = entries[key]?.toLongOrNull() ?: 0L
    fun put(key: String, value: String?) =
        copy(entries = if (value == null) entries - key else entries + (key to value))
    fun toggle(key: String) = put(key, if (key in entries) null else "1")
    fun step(key: String, limit: Long = Long.MAX_VALUE) =
        if (count(key) >= limit) this else put(key, (count(key) + 1).toString())
    val selected get() = this["selected"] ?: "3"
    internal fun json() = buildJsonObject {
        put("place", JsonArray(listOf(place.name, place.arabic, place.latitude.toString(),
            place.longitude.toString(), place.zoneId, place.method).map(::JsonPrimitive)))
        put("entries", JsonObject(entries.mapValues { JsonPrimitive(it.value) }))
    }
}

private val dayKey = Regex("""(\d{4}-\d\d-\d\d)/(Fajr|Dhuhr|Asr|Maghrib|Isha|day)/(done|sunnah|adhkar|makeup|mosque|home|other|fast|witr|duha|night)""")
private val dhikrKey = Regex("""(\d{4}-\d\d-\d\d)/(am|pm|custom|Fajr|Dhuhr|Asr|Maghrib|Isha)/d[0-9]{1,4}""")
private val customId = Regex("""[1-9][0-9]{0,3}""")

internal fun readPractice(json: JsonObject): Practice {
    require(json.keys == setOf("place", "entries"))
    fun JsonElement.string() = jsonPrimitive.also { require(it.isString) }.content
    val p = json.getValue("place").jsonArray.map { it.string() }
    require(p.size == 6)
    val place = Place(p[0], p[1], p[2].toDouble(), p[3].toDouble(), p[4], p[5])
    val map = json.getValue("entries").jsonObject.mapValues { it.value.string() }
    fun isCounter(id: String) = id.matches(customId) && (id.toInt() in 1..18 || "name/$id" in map)
    for ((key, v) in map) {
        val id = key.substringAfter('/')
        require(when {
            key == "selected" -> isCounter(v)
            key == "last" -> validRef(v)
            key.startsWith("bookmark/") || key.startsWith("read/") -> validRef(id) && v == "1"
            key.startsWith("name/") || key.startsWith("custom/") ->
                id.matches(customId) && id.toInt() > 18 && v.isNotBlank() && v.length <= 300
            key.startsWith("goal/") -> (isCounter(id) || "custom/$id" in map) && v.toInt() in 1..9999
            key.startsWith("counter/") -> isCounter(id) && id != "3" && v.toLong() >= 0L
            dayKey.matches(key) -> LocalDate.parse(key.substringBefore('/')).year > 0 && v == "1"
            dhikrKey.matches(key) -> LocalDate.parse(key.substringBefore('/')).year > 0 && v.toInt() in 0..9999
            else -> validPlanner(key, v, map)
        })
    }
    return Practice(place, map)
}

data class Alerts(
    val enabled: Set<Prayer> = emptySet(),
    val adhan: Boolean = false,
    val lead: Int = 0,
    val iqamah: Boolean = false,
) {
    init { require(lead in listOf(0, 5, 10, 15)) }
}

enum class Signal { Before, PrayerTime, Iqamah }
data class Event(val prayer: Prayer, val kind: Signal, val at: Instant) {
    val id get() = 100 + 3 * prayer.ordinal + kind.ordinal
}

// Keep the next instance of every combination, including yesterday's late Isha.
fun plan(now: Instant, place: Place, alerts: Alerts): List<Event> {
    if (alerts.enabled.isEmpty()) return emptyList()
    val date = now.toLocalDateTime(place.zone).date
    return (-1..2).flatMap { place.times(date.plus(it, DateTimeUnit.DAY)) }
        .filter { it.prayer in alerts.enabled }.flatMap { t ->
            buildList {
                if (alerts.lead > 0) add(Event(t.prayer, Signal.Before, t.at - alerts.lead.minutes))
                add(Event(t.prayer, Signal.PrayerTime, t.at))
                if (alerts.iqamah) add(Event(t.prayer, Signal.Iqamah, t.at + 15.minutes))
            }
        }.filter { it.at > now }.sortedBy { it.at }.distinctBy { it.id }
}

data class Device(
    val library: Library = Library.Loading,
    val alerts: Alerts = Alerts(),
    val schedule: (Alerts) -> Unit = {},
    val exact: Boolean = false,
    val requestExact: () -> Unit = {},
    val heading: Float? = null,
    val compass: (Boolean) -> Unit = {},
    val playing: Boolean = false,
    val preview: () -> Unit = {},
    val failed: Boolean = false,
    val planner: PlannerDevice = PlannerDevice(),
    val version: String = "",
    val notice: suspend (String) -> String? = { null },
)
