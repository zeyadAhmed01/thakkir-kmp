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
import androidx.compose.ui.semantics.*

internal fun Lunar.label(ar: Boolean): String {
    val names = if (ar) listOf("محرم","صفر","ربيع الأول","ربيع الآخر","جمادى الأولى","جمادى الآخرة",
        "رجب","شعبان","رمضان","شوال","ذو القعدة","ذو الحجة")
    else listOf("Muharram","Safar","Rabi I","Rabi II","Jumada I","Jumada II",
        "Rajab","Sha’ban","Ramadan","Shawwal","Dhu al-Qadah","Dhu al-Hijjah")
    return "$day ${names[month - 1]} $year".digits(ar)
}

private fun fastLabel(id: String, ar: Boolean) = when (id) {
    "white" -> ar.tr("White days", "الأيام البيض")
    "weekly" -> ar.tr("Mon & Thu", "الاثنين والخميس")
    "ashura" -> ar.tr("Ashura", "عاشوراء")
    "arafah" -> ar.tr("Arafah", "عرفة")
    else -> ar.tr("Ramadan", "رمضان")
}

@Composable
internal fun CalendarScreen(ar: Boolean, p: Practice, counter: SebhaCounter, today: LocalDate,
    device: PlannerDevice, close: () -> Unit) {
    var day by remember { mutableStateOf(today) }
    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf("") }
    var jump by remember { mutableIntStateOf(0) }
    var target by remember { mutableStateOf("") }
    val first = LocalDate(day.year, day.month.number, 1)
    val events = remember(p) { p.events() }
    val offset = first.dayOfWeek.isoDayNumber % 7
    val selected = p.lunar(day, device.lunar)
    val shift = p.count("adjust").toInt()
    if (adding) {
        var title by remember { mutableStateOf("") }
        var time by remember { mutableStateOf("09:00") }
        Sheet(ar.tr("New event", "مناسبة جديدة"), ar, { adding = false }) {
            Heading(ar, day.toString().digits(ar))
            Field(ar, ar.tr("Title", "العنوان"), "eventName", title, 100) { title = it }
            Field(ar, ar.tr("Local time", "التوقيت المحلي") + " · HH:mm", "eventTime", time, 5) { time = it.asciiDigits() }
            Note(ar, ar.tr("Enable event alerts separately in Reminders.", "فعّل تنبيهات المناسبات من قسم التذكيرات."))
            val event = runCatching {
                Occasion.parse(Clock.System.now().toEpochMilliseconds().toString(), "$day|$time|${title.trim()}")
            }.getOrNull()
            if (event != null) Pill(ar.tr("Save", "حفظ"), "saveEvent", true) {
                counter.practice { it.put("event/${event.id}", event.encode()) }
                adding = false
            }
        }
        return
    }
    Sheet(ar.tr("Calendar", "التقويم"), ar, close, scrollKey = jump) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Pill(ar.tr("Prev", "السابق"), "prevMonth", false) {
                if (first.year > 1900 || first.month.number > 1) day = first.minus(1, DateTimeUnit.MONTH)
            }
            Heading(ar, first.toString().take(7).digits(ar))
            Pill(ar.tr("Next", "التالي"), "nextMonth", false) {
                if (first.year < 2199 || first.month.number < 12) day = first.plus(1, DateTimeUnit.MONTH)
            }
        }
        val dates = remember(first, shift) {
            List(42) { i ->
                val d = first.shift(i - offset)
                d to p.lunar(d, device.lunar)
            }
        }
        Row {
            val days = ar.tr("Su Mo Tu We Th Fr Sa", "ح ن ث ر خ ج س").split(' ')
            days.forEach { BasicText(it, Modifier.weight(1f), style = typeStyle(ar, 13, Muted, true).copy(textAlign = TextAlign.Center)) }
        }
        dates.chunked(7).filter { week -> week.any { it.first.month == day.month } }.forEach { week ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                week.forEach { (d, lunar) ->
                    val picked = d == day
                    val marked = events.any { it.day == d }
                    if (d.month != day.month) Spacer(Modifier.weight(1f))
                    else Column(Modifier.weight(1f).testTag("date$d").clip(RoundedCornerShape(12.dp))
                        .background(if (picked) Teal else if (d == today) LocalPalette.current.wash else LocalPalette.current.card)
                        .semantics {
                            this.selected = picked
                            contentDescription = listOfNotNull(d.toString().digits(ar), lunar?.label(ar),
                                if (marked) ar.tr("Event", "مناسبة") else null).joinToString(", ")
                        }
                        .clickable(role = Role.Button) { day = d; deleting = "" }.heightIn(min = 52.dp).padding(vertical = 3.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        BasicText(d.day.toString().digits(ar), style = typeStyle(ar, 15, if (picked) Surface else Ink, true))
                        BasicText(((lunar?.day?.toString() ?: "–") + if (marked) " •" else "").digits(ar),
                            style = typeStyle(ar, 12, if (picked) Surface else Teal, true))
                    }
                }
            }
        }
        Panel {
            Heading(ar, selected?.label(ar) ?: ar.tr("Outside calendar range", "خارج نطاق التقويم"))
            Note(ar, day.toString().digits(ar) + "   ·   " + p.place.zoneId)
            if (selected != null) {
                val tags = fasts(day, selected).map { fastLabel(it, ar) }.toMutableList()
                if (selected.month == 10 && selected.day == 1) tags += ar.tr("Eid al-Fitr", "عيد الفطر")
                if (selected.month == 12 && selected.day == 10) tags += ar.tr("Eid al-Adha", "عيد الأضحى")
                if (tags.isNotEmpty()) Heading(ar, tags.joinToString("  ·  "))
            }
            Options {
                Pill(ar.tr("Today", "اليوم"), "calendarToday", false) { day = today; jump++ }
                Pill(ar.tr("+ Event", "+ مناسبة"), "addEvent", true) { adding = true }
            }
            Field(ar, ar.tr("Jump to date", "انتقل إلى تاريخ") + " · YYYY-MM-DD", "dateJump", target, 10) { target = it.asciiDigits() }
            val d = runCatching { dateOf(target) }.getOrNull()
            if (d != null) Pill(ar.tr("Go", "انتقال"), "goDate", false) { day = d; target = ""; jump++ }
        }
        if (events.isNotEmpty()) {
            Heading(ar, ar.tr("My events", "مناسباتي"))
            events.forEach { event ->
                Panel {
                    BasicText(event.title, style = typeStyle(ar, 17, Ink, true))
                    Options {
                        Pill("${event.day}  ${event.time}".digits(ar), "open${event.id}", event.day == day) { day = event.day; jump++ }
                        val confirm = deleting == event.id
                        Pill(if (confirm) ar.tr("Confirm", "تأكيد") else ar.tr("Delete", "حذف"), "delete${event.id}", false) {
                            if (confirm) {
                                counter.practice { it.put("event/${event.id}", null) }
                                deleting = ""
                            } else deleting = event.id
                        }
                    }
                }
            }
        }
        Panel {
            Heading(ar, ar.tr("Hijri adjustment", "ضبط التاريخ الهجري"))
            Note(ar, ar.tr("Umm al-Qura by civil date. Check local moon sightings before planning a fast.",
                "تقويم أم القرى حسب اليوم المدني. راجع الرؤية المحلية قبل تحديد الصيام."))
            Options {
                (-2..2).forEach { v ->
                    Pill(v.toString().digits(ar), "adjust$v", shift == v) {
                        counter.practice { it.put("adjust", v.toString()) }
                    }
                }
            }
        }
    }
}

@Composable
internal fun Reminders(ar: Boolean, p: Practice, counter: SebhaCounter, device: PlannerDevice,
    allowed: Boolean, permission: () -> Unit, close: () -> Unit) {
    val selected = device.prompts
    val next = remember(p, selected) { runCatching { p.nextNotices(Clock.System.now(), selected, device.lunar) }.getOrDefault(emptyList()) }
    Sheet(ar.tr("Reminders", "التذكيرات"), ar, close) {
        Note(ar, ar.tr("Quiet local alerts. Android can delay them. Prayer alerts have separate controls.",
            "تذكيرات محلية صامتة قد يؤخرها أندرويد. تنبيهات الصلاة مستقلة."))
        if (!allowed) Pill(ar.tr("Allow notifications", "السماح بالإشعارات"), "noticePermission", true, permission)
        if (device.failed) Note(ar, ar.tr("Check the saved city and notification access.", "راجع المدينة وإذن الإشعارات."))
        Prompt.entries.forEach { kind ->
            val on = kind in selected
            val label = when (kind) {
                Prompt.Fasting -> ar.tr("Fasting • 20:00 the day before", "الصيام • الثامنة مساءً قبلها بيوم")
                Prompt.Events -> ar.tr("Events • chosen time", "المناسبات • الوقت المحدد")
                Prompt.Tasks -> ar.tr("Open tasks • 09:00 and 21:00", "المهام المتبقية • ٩ صباحًا ومساءً")
                Prompt.Taraweeh -> ar.tr("Taraweeh • Isha +45 min", "التراويح • بعد العشاء بـ٤٥ دقيقة")
            }
            val due = next.find { it.kind == kind }?.at?.toLocalDateTime(p.place.zone)
            val detail = when {
                !on -> ar.tr("Off", "متوقف")
                !allowed -> ar.tr("Permission required", "الإذن مطلوب")
                due == null -> ar.tr("On • nothing pending", "مفعّل • لا شيء مجدول")
                else -> ar.tr("Next ", "التالي ") + due.toString().take(16).replace('T', ' ').digits(ar)
            }
            Choice(ar, label, "prompt$kind", detail, on) {
                if (!allowed && !on) permission() else device.reminders(if (on) selected - kind else selected + kind)
            }
            if (kind == Prompt.Fasting) {
                Panel {
                    Note(ar, ar.tr("Choose days, then enable fasting reminders.", "اختر الأيام ثم فعّل تذكيرات الصيام."))
                    Options {
                        fastOptions.forEach { key ->
                            Pill(fastLabel(key, ar), "fast$key", p["fast/$key"] != null) {
                                counter.practice { it.toggle("fast/$key") }
                            }
                        }
                    }
                }
            }
        }
        Pill(ar.tr("Mute all planner alerts", "كتم كل تذكيرات الخطة"), "mutePlanner", false) { device.reminders(emptySet()) }
    }
}
