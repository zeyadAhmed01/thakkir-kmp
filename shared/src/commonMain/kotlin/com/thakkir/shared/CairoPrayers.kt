package com.thakkir.shared

import com.batoulapps.adhan2.CalculationMethod
import com.batoulapps.adhan2.Coordinates
import com.batoulapps.adhan2.PrayerTimes
import com.batoulapps.adhan2.data.DateComponents
import kotlinx.datetime.*
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

internal enum class Prayer(val english: String, val arabic: String) {
    Fajr("Fajr", "الفجر"),
    Dhuhr("Dhuhr", "الظهر"),
    Asr("Asr", "العصر"),
    Maghrib("Maghrib", "المغرب"),
    Isha("Isha", "العشاء"),
}

internal data class PrayerTime(val prayer: Prayer, val at: Instant) {
    val local get() = at.toLocalDateTime(cairoZone)
    val time get() = local.hour.toString().padStart(2, '0') + ":" + local.minute.toString().padStart(2, '0')
}

internal val cairoZone = TimeZone.of("Africa/Cairo")
private val cairo = Coordinates(30.0444196, 31.2357116)

internal fun cairoTimes(date: LocalDate): List<PrayerTime> {
    val times = PrayerTimes(
        cairo, DateComponents(date.year, date.month.number, date.day),
        CalculationMethod.EGYPTIAN.parameters,
    )
    return listOf(
        PrayerTime(Prayer.Fajr, times.fajr),
        PrayerTime(Prayer.Dhuhr, times.dhuhr),
        PrayerTime(Prayer.Asr, times.asr),
        PrayerTime(Prayer.Maghrib, times.maghrib),
        PrayerTime(Prayer.Isha, times.isha),
    )
}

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

internal fun prayerDay(now: Instant = Clock.System.now()): PrayerDay {
    val date = now.toLocalDateTime(cairoZone).date
    val times = cairoTimes(date)
    return PrayerDay(
        today = date,
        operationalDate = if (now < times.first().at) date.minus(1, DateTimeUnit.DAY) else date,
        times = times,
        tomorrow = cairoTimes(date.plus(1, DateTimeUnit.DAY)),
    )
}

enum class ReminderStatus { Idle, Pending, Muted, Blocked, Sent, Failed }
data class ReminderState(val seconds: Int = 10, val status: ReminderStatus = ReminderStatus.Idle)
enum class ReminderAction { ShortDelay, LongDelay, Send, Mute, Unmute, Settings }
