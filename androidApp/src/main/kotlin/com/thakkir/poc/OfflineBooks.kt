package com.thakkir.poc

import android.content.Context
import android.icu.util.Calendar
import android.icu.util.IslamicCalendar
import android.icu.util.TimeZone
import com.thakkir.shared.*
import kotlinx.datetime.LocalDate

private val calendars = ThreadLocal.withInitial {
    IslamicCalendar(TimeZone.getTimeZone("UTC")).apply {
        calculationType = IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
    }
}

internal fun lunarDate(date: LocalDate): Lunar? {
    val calendar = requireNotNull(calendars.get())
    // Input is already the saved city's civil date. Avoid midnight DST and device zone effects.
    val epoch = java.time.LocalDate.parse(date.toString()).toEpochDay()
    calendar.timeInMillis = epoch * 86400000L + 43200000L
    val year = calendar.get(Calendar.YEAR)
    if (year !in 1300..1600) return null
    return Lunar(year, calendar.get(Calendar.MONTH) + 1, calendar.get(Calendar.DAY_OF_MONTH))
}

internal fun readBooks(context: Context): Books {
    fun part(name: String, hash: String, count: Int): List<Saying> {
        val data = verifiedAsset(context, name, hash)
        return data.inputStream().bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.map { line ->
                val columns = line.split('|', limit = 3)
                check(columns[0].isNotBlank() && columns[2].isNotBlank())
                Saying(columns[0], columns[1].toInt(), columns[2])
            }.toList().also { check(it.size == count) }
        }
    }
    return Books(
        part("bukhari0.txt", "bef82fd01b3f0eb9545de45730a29dabe7daa98c9f5c7619a794ae4ff6aceff0", 3800) +
        part("bukhari1.txt", "26a3cb0bb8718db36715765d28a8c201d6c0a77739fffe091c00d890643837f8", 3780),
        part("muslim0.txt", "399ac842f07b4ef035e3a958ebda2f3d690edb4bde59b22cc6063278f2a93e18", 3800) +
        part("muslim1.txt", "84e700d63dda503fc6058cfe31af121bbae1d6bc2cef48d033ce58e07b442d39", 3560),
    )
}
