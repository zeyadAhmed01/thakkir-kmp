package com.thakkir.shared

import com.batoulapps.adhan2.CalculationMethod
import com.batoulapps.adhan2.Coordinates
import com.batoulapps.adhan2.PrayerTimes
import com.batoulapps.adhan2.data.DateComponents
import kotlinx.datetime.*
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

enum class Prayer(val english: String, val arabic: String) {
    Fajr("Fajr", "الفجر"),
    Dhuhr("Dhuhr", "الظهر"),
    Asr("Asr", "العصر"),
    Maghrib("Maghrib", "المغرب"),
    Isha("Isha", "العشاء"),
}

data class PrayerTime(val prayer: Prayer, val at: Instant, val zone: TimeZone = cairoZone) {
    val local get() = at.toLocalDateTime(zone)
    val time get() = local.hour.toString().padStart(2, '0') + ":" + local.minute.toString().padStart(2, '0')
}

internal val cairoZone = TimeZone.of("Africa/Cairo")
data class Place(
    val name: String, val arabic: String, val latitude: Double, val longitude: Double,
    val zoneId: String, val method: String,
) {
    val zone get() = TimeZone.of(zoneId)
    private val coords get() = Coordinates(latitude, longitude)
    val bearing get() = com.batoulapps.adhan2.Qibla(coords).direction
    init {
        require(name.isNotBlank() && arabic.isNotBlank() && name.length <= 40 && arabic.length <= 40)
        require(latitude in -65.0..65.0 && longitude in -180.0..180.0 && method in methods)
        require(zoneId in TimeZone.availableZoneIds || zoneId == "UTC")
    }

    fun times(date: LocalDate): List<PrayerTime> {
        val times = PrayerTimes(
            coords, DateComponents(date.year, date.month.number, date.day),
            CalculationMethod.valueOf(method).parameters,
        )
        return listOf(times.fajr, times.dhuhr, times.asr, times.maghrib, times.isha)
            .mapIndexed { i, at -> PrayerTime(Prayer.entries[i], at, zone) }
            .also { list ->
                require(list.first().local.date == date && list.zipWithNext().all { it.first.at < it.second.at })
            }
    }
}

val methods = listOf("EGYPTIAN", "MUSLIM_WORLD_LEAGUE", "UMM_AL_QURA", "DUBAI", "KARACHI", "NORTH_AMERICA")
val cities = listOf(
    Place("Cairo", "القاهرة", 30.0444196, 31.2357116, "Africa/Cairo", "EGYPTIAN"),
    Place("Alexandria", "الإسكندرية", 31.2001, 29.9187, "Africa/Cairo", "EGYPTIAN"),
    Place("Makkah", "مكة المكرمة", 21.3891, 39.8579, "Asia/Riyadh", "UMM_AL_QURA"),
    Place("Madinah", "المدينة المنورة", 24.5247, 39.5692, "Asia/Riyadh", "UMM_AL_QURA"),
    Place("Dubai", "دبي", 25.2048, 55.2708, "Asia/Dubai", "DUBAI"),
    Place("London", "لندن", 51.5074, -0.1278, "Europe/London", "MUSLIM_WORLD_LEAGUE"),
    Place("New York", "نيويورك", 40.7128, -74.006, "America/New_York", "NORTH_AMERICA"),
)

internal fun cairoTimes(date: LocalDate) = cities.first().times(date)

internal data class PrayerDay(
    val today: LocalDate,
    val operationalDate: LocalDate,
    val times: List<PrayerTime>,
    val tomorrow: List<PrayerTime>,
) {
    // Calendar dates avoid assuming a 24-hour day at DST transitions.
    fun upcoming(now: Instant, muted: Set<Prayer> = emptySet(), offsetMinutes: Int = 0): List<PrayerTime> =
        (times + tomorrow.take(1))
            .filterNot { it.prayer in muted }
            .map { it.copy(at = it.at + offsetMinutes.minutes) }
            .filter { it.at > now }
}

internal fun prayerDay(now: Instant = Clock.System.now(), place: Place = cities.first()): PrayerDay {
    val date = now.toLocalDateTime(place.zone).date
    val times = place.times(date)
    return PrayerDay(
        today = date,
        operationalDate = if (now < times.first().at) date.minus(1, DateTimeUnit.DAY) else date,
        times = times,
        tomorrow = place.times(date.plus(1, DateTimeUnit.DAY)),
    )
}

enum class ReminderStatus { Idle, Pending, Muted, Blocked, Sent, Failed }
data class ReminderState(val seconds: Int = 10, val status: ReminderStatus = ReminderStatus.Idle)
enum class ReminderAction { ShortDelay, LongDelay, Send, Mute, Unmute, Settings }
