package com.thakkir.shared.data

import com.thakkir.shared.*
import kotlinx.serialization.json.*

enum class Theme { System, Light, Dark }

data class Preferences(
    val language: AppLanguage = AppLanguage.English,
    val theme: Theme = Theme.System,
    val largeText: Boolean = false,
    val practice: Practice = Practice(),
)

data class Snapshot(
    val count: Long,
    val preferences: Preferences,
    val legacy: String? = null,
)

enum class Source { Native, Web, Undo }
data class Review(val before: Snapshot, val after: Snapshot, val source: Source)

const val MAX_BACKUP_BYTES = 2 * 1024 * 1024
private const val FORMAT = "thakkir.android"
private val preferenceKeys = setOf("language", "theme", "largeText")

internal fun Preferences.json() = buildJsonObject {
    put("language", language.tag)
    put("theme", theme.name.lowercase())
    put("largeText", largeText)
    if (practice != Practice()) put("practice", practice.json())
}

private fun JsonElement.text() = jsonPrimitive.also { require(it.isString) }.content
private fun JsonElement.flag() = jsonPrimitive.also { require(!it.isString) }.boolean
private fun JsonElement.countValue(): Long {
    val number = jsonPrimitive
    require(!number.isString && number.content.matches(Regex("0|[1-9][0-9]{0,18}")))
    return number.long
}

internal fun parsePreferences(obj: JsonObject): Preferences {
    require(obj.keys - "practice" == preferenceKeys)
    return Preferences(
        AppLanguage.entries.single { it.tag == obj.getValue("language").text() },
        Theme.entries.single { it.name.lowercase() == obj.getValue("theme").text() },
        obj.getValue("largeText").flag(),
        obj["practice"]?.let { readPractice(it.jsonObject) } ?: Practice(),
    )
}

private fun checkDepthAndKeys(raw: String): Int {
    require(raw.length <= MAX_BACKUP_BYTES && raw.encodeToByteArray().size <= MAX_BACKUP_BYTES)
    var quoted = false
    var escaped = false
    var depth = 0
    var keys = 0
    for (c in raw) {
        if (escaped) escaped = false
        else if (quoted && c == '\\') escaped = true
        else if (c == '"') quoted = !quoted
        else if (!quoted) when (c) {
            '[', '{' -> require(++depth <= 48)
            ']', '}' -> require(--depth >= 0)
            ':' -> keys++
        } else require(c >= ' ')
    }
    require(depth == 0 && !quoted)
    return keys
}

private fun JsonElement.keyCount(): Int = when (this) {
    is JsonObject -> size + values.sumOf { it.keyCount() }
    is JsonArray -> sumOf { it.keyCount() }
    is JsonPrimitive -> {
        if (!isString && this !is JsonNull && booleanOrNull == null) {
            require(content.matches(numberSyntax) && double.isFinite())
        }
        0
    }
}
private val numberSyntax = Regex("""-?(0|[1-9][0-9]*)(\.[0-9]+)?([Ee][-+]?[0-9]+)?""")

private fun parse(raw: String): JsonObject {
    val size = checkDepthAndKeys(raw)
    val root = Json.parseToJsonElement(raw).jsonObject
    require(root.keyCount() == size) // Never silently accept duplicate JSON keys.
    return root
}

fun Snapshot.exportJson(): String {
    require(count >= 0)
    return buildJsonObject {
        put("format", FORMAT)
        put("version", 3)
        putJsonObject("data") {
            put("count", count)
            put("settings", preferences.json())
            put("legacy", legacy?.let { Json.parseToJsonElement(it) } ?: JsonNull)
        }
    }.toString().also { checkDepthAndKeys(it) }
}

private fun webData(root: JsonObject): JsonObject {
    val data = if ("version" in root) {
        require(root.getValue("version").countValue() == 2L)
        require(root.keys == setOf("version", "state") || root.keys == setOf("version", "data"))
        (root["data"] ?: root.getValue("state")).jsonObject
    } else {
        require("data" !in root && "state" !in root && "format" !in root)
        root
    }
    require(data.keys.any { it in setOf("sebhaProgress", "tasks", "dailyPrayers", "quranBookmark", "history", "prayerProfile") })
    data["sebhaProgress"]?.jsonObject?.values?.forEach { it.countValue() }
    data["theme"]?.let { require(it.text() in setOf("light", "dark")) }
    data["isMuted"]?.flag()
    data["dailyPrayers"]?.jsonObject
    data["prayerProfile"]?.jsonObject
    data["history"]?.jsonArray?.forEach { it.jsonObject }
    data["tasks"]?.jsonArray?.forEach {
        val task = it.jsonObject
        require(task.getValue("id").text().isNotBlank() && task.getValue("title").text().isNotBlank())
        task["progress"]?.countValue()
        task["target"]?.countValue()
    }
    data["quranBookmark"]?.takeUnless { it is JsonNull }?.jsonObject?.let {
        require(it.getValue("surah").countValue() in 1L..114L)
        require(it.getValue("ayah").countValue() in 1L..286L)
    }
    return data
}

internal fun decodeNative(root: JsonObject): Snapshot {
    require(root.keys == setOf("version", "format", "data"))
    require(root.getValue("format").text() == FORMAT && root.getValue("version").countValue() in 1L..3L)
    val obj = root.getValue("data").jsonObject
    require(obj.keys == setOf("count", "settings", "legacy"))
    val legacy = obj.getValue("legacy").takeUnless { it is JsonNull }?.jsonObject
    legacy?.let { webData(it) }
    return Snapshot(obj.getValue("count").countValue(), parsePreferences(obj.getValue("settings").jsonObject), legacy?.toString())
}

fun reviewBackup(raw: String, current: Snapshot): Review {
    val root = parse(raw.removePrefix("\uFEFF"))
    if ("format" in root) return Review(current, decodeNative(root), Source.Native)
    val data = webData(root)
    var practice = current.preferences.practice
    data["sebhaProgress"]?.jsonObject?.forEach { (id, value) ->
        if (id != "3" && id in (1..18).map { it.toString() }) practice = practice.put("counter/$id", value.countValue().toString())
    }
    data["quranBookmark"]?.takeUnless { it is JsonNull }?.jsonObject?.let {
        val ref = it.getValue("surah").countValue().toString() + ":" + it.getValue("ayah").countValue()
        require(validRef(ref))
        practice = practice.put("last", ref).put("bookmark/$ref", "1")
    }
    val next = current.copy(
        count = data["sebhaProgress"]?.jsonObject?.get("3")?.countValue() ?: current.count,
        preferences = current.preferences.copy(practice = practice, theme = when (data["theme"]?.text()) {
            "light" -> Theme.Light
            "dark" -> Theme.Dark
            else -> current.preferences.theme
        }),
        legacy = root.toString(),
    )
    next.exportJson() // The retained web payload must fit inside a later native export.
    return Review(current, next, Source.Web)
}

internal fun SebhaRow.snapshot(initial: Preferences) = Snapshot(
    count.also { require(it >= 0) },
    preferences?.let { parsePreferences(Json.parseToJsonElement(it).jsonObject) } ?: initial,
    legacy,
)
