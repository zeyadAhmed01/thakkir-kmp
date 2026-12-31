package com.thakkir.shared

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.thakkir.shared.data.SebhaCounter
import kotlinx.datetime.*
import kotlin.time.Clock

import androidx.compose.ui.text.style.TextAlign

@Composable
internal fun SummaryPanel(ar: Boolean, p: Practice, s: Stats, today: LocalDate, badges: Boolean, close: () -> Unit) {
    var weeks by remember { mutableIntStateOf(0) }
    val end = today.shift(-weeks * 7)
    val dates = (6 downTo 0).map { end.shift(-it) }
    val tiers = if (ar) listOf("برونزي","فضي","ذهبي","ماسي") else listOf("Bronze","Silver","Gold","Diamond")
    val level = rank(s.points)
    val next = listOf(50000L, 250000L, 2000000L).getOrNull(level)
    Sheet(if (badges) ar.tr("Achievements", "الإنجازات") else ar.tr("Statistics", "الإحصائيات"), ar, close) {
        Panel {
            Heading(ar, tiers[level] + "  ·  " + s.points.toString().digits(ar) + ar.tr(" points", " نقطة"))
            if (next != null) {
                Meter(s.points.toFloat() / next)
                Note(ar, tiers[level + 1] + "  ·  " + next.toString().digits(ar))
            }
            Note(ar, ar.tr("1 per saved tasbeeh, 10 per prayer or completed task, 50 per tasbeeh task. Undo and counter resets update totals.",
                "نقطة لكل تسبيحة محفوظة و١٠ للصلاة أو المهمة المكتملة و٥٠ لمهمة التسبيح. يتغير المجموع بالتراجع وتصفير العداد."))
        }
        if (badges) {
            val rows = listOf(
                Triple(ar.tr("Five prayers • days in a row", "الصلوات الخمس • أيام متتالية"), s.fiveBest.toLong(), listOf(30,365)),
                Triple(ar.tr("All five at the mosque • days", "الخمس في المسجد • أيام متتالية"), s.mosqueBest.toLong(), listOf(7,30)),
                Triple(ar.tr("Tasbeeh", "التسبيح"), s.beads, listOf(5000,50000)),
                Triple(ar.tr("Complete readings", "الختمات"), s.rounds, listOf(1,5)),
            )
            val earned = rows.sumOf { (_, value, levels) -> levels.count { value >= it } }
            Heading(ar, ar.tr("Unlocked", "المكتسبة") + "   " + "$earned / 8".digits(ar))
            rows.forEachIndexed { category, (name, value, levels) ->
                levels.forEach { threshold ->
                    val unlocked = value >= threshold
                    Panel {
                        BasicText((if (unlocked) "◆  " else "◇  ") + name, Modifier.testTag("badge$category-$threshold"),
                            style = typeStyle(ar, 17, if (unlocked) Teal else Ink, true))
                        Meter(value.toFloat() / threshold)
                        Note(ar, "$value / $threshold".digits(ar) + if (unlocked) "   ✓" else "")
                    }
                }
            }
        } else {
            Panel {
                Heading(ar, ar.tr("Weekly prayer log", "سجل الصلاة الأسبوعي"))
                Note(ar, "${dates.first()}  –  $end".digits(ar))
                val counts = dates.map { d -> Prayer.entries.count { p["$d/$it/done"] != null } }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    counts.forEachIndexed { i, value ->
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            BasicText(value.toString().digits(ar), style = typeStyle(ar, 15, Ink, true))
                            Box(Modifier.height(88.dp).width(18.dp).clip(RoundedCornerShape(8.dp))
                                .background(LocalPalette.current.wash), contentAlignment = Alignment.BottomCenter) {
                                Box(Modifier.fillMaxWidth().fillMaxHeight(value / 5f).background(Teal))
                            }
                            Note(ar, dates[i].day.toString().digits(ar))
                        }
                    }
                }
                Heading(ar, "${counts.sum()} / 35".digits(ar))
                Options {
                    Pill(ar.tr("Earlier", "الأسبق"), "priorWeek", false) { if (end.year > 1900) weeks++ }
                    if (weeks > 0) {
                        Pill(ar.tr("Later", "التالي"), "nextWeek", false) { weeks-- }
                        Pill(ar.tr("Current", "الحالي"), "currentWeek", false) { weeks = 0 }
                    }
                }
            }
            Panel {
                Heading(ar, ar.tr("All records", "كل السجلات"))
                val rows = listOf(
                    ar.tr("Fard prayers", "الفرائض") to s.prayers,
                    ar.tr("At mosque", "في المسجد") to s.mosque,
                    ar.tr("Current streak", "التتابع الحالي") to s.streak,
                    ar.tr("Best target streak", "أفضل تتابع للهدف") to s.best,
                    ar.tr("Best mosque streak", "أفضل تتابع للمسجد") to s.mosqueBest,
                    ar.tr("Makeup entries", "سجلات القضاء") to s.makeup,
                    ar.tr("Fasting days", "أيام الصيام") to s.fasts,
                    ar.tr("Completed tasks", "المهام المكتملة") to s.completed,
                    ar.tr("Tasbeeh", "التسبيح") to s.beads,
                    ar.tr("Verses read", "الآيات المقروءة") to s.verses,
                    ar.tr("Khatmah", "الختمات") to s.rounds,
                )
                rows.forEach { (title, count) ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        BasicText(title, Modifier.weight(1f), style = typeStyle(ar, 16))
                        BasicText(count.toString().digits(ar), style = typeStyle(ar, 18, Teal, true))
                    }
                }
            }
        }
    }
}
