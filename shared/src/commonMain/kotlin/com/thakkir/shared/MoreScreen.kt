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

import androidx.compose.foundation.lazy.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.style.TextAlign

internal enum class Area(val en: String, val ar: String) {
    Calendar("Calendar", "التقويم"), Tasks("Tasks", "المهام"), Khatmah("Khatmah", "الختمة"),
    Journey("Prayer Journey", "رحلة الصلاة"), Hadith("Hadith", "الحديث"), Dua("Supplications", "الأدعية"),
    Statistics("Statistics", "الإحصائيات"), Badges("Achievements", "الإنجازات"), Reminders("Reminders", "التذكيرات")
}

private fun tiers(ar: Boolean) = if (ar) listOf("برونزي","فضي","ذهبي","ماسي") else listOf("Bronze","Silver","Gold","Diamond")

@Composable
private fun Seed(health: Int) {
    val color = Teal
    Canvas(Modifier.size(69.dp)) {
        val u = size.width / 100
        fun pt(x: Int, y: Int) = Offset(x*u, y*u)
        drawCircle(color.copy(alpha = .1f))
        drawLine(color, pt(50,78), pt(50,29), 3*u, StrokeCap.Round)
        repeat(2 + health * 4 / 100) { i ->
            val side = if (i % 2 == 0) -1 else 1
            val x = 50 + 13 * side
            val y = 57 - i / 2 * 15
            rotate(-side * 35f, pt(x,y)) {
                drawOval(color, pt(x-15,y-7), androidx.compose.ui.geometry.Size(30*u,14*u))
            }
        }
        drawLine(Color(0xFFBF9857), pt(32,79), pt(68,79), 5*u, StrokeCap.Round)
    }
}

@Composable
internal fun MoreScreen(ar: Boolean, p: Practice, base: Long, counter: SebhaCounter,
    device: Device, allowed: Boolean, permission: () -> Unit) {
    var route by remember { mutableStateOf<Area?>(null) }
    val close: () -> Unit = { route = null }
    val today = currentDay(p.place)
    val civil = Clock.System.now().toLocalDateTime(p.place.zone).date
    val stats = remember(p, base, today) { p.stats(today, base) }
    val planner = device.planner
    when (val area = route) {
        Area.Calendar -> CalendarScreen(ar, p, counter, civil, planner, close)
        Area.Tasks -> Tasks(ar, p, counter, today, close)
        Area.Khatmah -> Khatmah(ar, p, counter, today, device.library, close)
        Area.Journey -> Journey(ar, p, counter, today, stats, close)
        Area.Hadith, Area.Dua -> TextCollection(ar, area == Area.Dua, p, counter, device, close)
        Area.Statistics, Area.Badges -> SummaryPanel(ar, p, stats, today, area == Area.Badges, close)
        Area.Reminders -> Reminders(ar, p, counter, planner, allowed, permission, close)
        null -> Unit
    }
    Page(ar.tr("Daily life", "يومي"), ar) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth().background(LocalPalette.current.wash, RoundedCornerShape(24.dp)).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Seed(stats.health)
                Column(Modifier.weight(1f)) {
                    Heading(ar, p.lunar(civil, planner.lunar)?.label(ar) ?: civil.toString())
                    Note(ar, ar.tr("Streak ", "التتابع ") + stats.streak.toString().digits(ar) +
                        ar.tr(" days  ·  ", " أيام  ·  ") + tiers(ar)[rank(stats.points)])
                    BasicText(stats.points.toString().digits(ar) + ar.tr(" points", " نقطة"), style = typeStyle(ar, 17, Teal, true))
                }
            }
            Area.entries.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    row.forEach { a ->
                        val label = ar.tr(a.en, a.ar)
                        val hint = when (a) {
                            Area.Calendar -> civil.toString().digits(ar)
                            Area.Tasks -> p.scheduledFor(today).size.toString().digits(ar) + ar.tr(" open", " متبقية")
                            Area.Khatmah -> p.plan?.let { "${it.page} / 604".digits(ar) } ?: ar.tr("Reading plan", "خطة القراءة")
                            Area.Journey -> ar.tr("Goals & makeup", "الأهداف والقضاء")
                            Area.Hadith -> ar.tr("Bukhari & Muslim", "البخاري ومسلم")
                            Area.Dua -> ar.tr("Quran & Sunnah", "القرآن والسنة")
                            Area.Statistics -> ar.tr("History & trends", "السجل والتقدم")
                            Area.Badges -> ar.tr("Levels & badges", "المستويات والأوسمة")
                            Area.Reminders -> ar.tr("Tasks, events and fasting", "المهام والمناسبات والصيام")
                        }
                        Column(Modifier.weight(1f).testTag("area$a").clip(RoundedCornerShape(18.dp))
                            .background(LocalPalette.current.card).clickable { route = a }
                            .heightIn(min = 92.dp).padding(13.dp), verticalArrangement = Arrangement.Center) {
                            BasicText(label, style = typeStyle(ar, 17, Teal, true))
                            Note(ar, hint)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Journey(ar: Boolean, p: Practice, counter: SebhaCounter, today: LocalDate, stats: Stats, close: () -> Unit) {
    var day by remember(today) { mutableStateOf(today) }
    var amount by remember { mutableStateOf(p["missed"] ?: "") }
    val goals = p.targets()
    val made = p.count("made")
    val missed = p.count("missed")
    Sheet(ar.tr("Prayer Journey", "رحلة الصلاة"), ar, close) {
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(15.dp)) {
                Seed(stats.health)
                Column {
                    Heading(ar, "${stats.health}%".digits(ar) + ar.tr(" • last 7 days", " • آخر ٧ أيام"))
                    Note(ar, ar.tr("Your plant reflects recorded targets.", "تعكس نبتتك الأهداف المسجلة."))
                }
            }
            val modes = if (ar) listOf("منتظم", "تدرّج", "عودة") else listOf("Regular", "Gradual", "Recovery")
            Options {
                Pace.entries.forEach { mode ->
                    Pill(modes[mode.ordinal], "pace$mode", mode == p.pace) {
                        counter.practice { it.put("pace", mode.name) }
                    }
                }
            }
            Note(ar, when (p.pace) {
                Pace.Regular -> ar.tr("All five daily prayers.", "الصلوات الخمس يوميًا.")
                Pace.Gradual -> ar.tr("Choose at least one prayer. Add goals at your own pace.", "اختر صلاة واحدة على الأقل وزد أهدافك تدريجيًا.")
                Pace.Recovery -> ar.tr("Start small. You can pause the streak for a difficult day.", "ابدأ بخطوة صغيرة. يمكنك تعليق التتابع ليوم صعب.")
            })
            Options {
                Prayer.entries.forEach { prayer ->
                    val on = prayer in goals
                    Pill(ar.tr(prayer.english, prayer.arabic), "target$prayer", on) {
                        if (p.pace != Pace.Regular && (!on || goals.size > 1)) {
                            val chosen = if (on) goals - prayer else goals + prayer
                            counter.practice { it.put("targets", chosen.joinToString(",")) }
                        }
                    }
                }
            }
            Note(ar, ar.tr("Current targets apply to your history. Five-prayer badges always require all five.",
                "تنطبق أهدافك الحالية على السجل. أوسمة الصلوات الخمس تتطلب إتمامها كلها."))
        }
        Panel {
            Heading(ar, ar.tr("Daily record", "السجل اليومي") + " · " + day.toString().digits(ar))
            Options {
                Pill(ar.tr("Previous", "السابق"), "journeyPrev", false) { if (day.year > 1900) day = day.shift(-1) }
                if (day < today) Pill(ar.tr("Today", "اليوم"), "journeyToday", false) { day = today }
            }
            Options {
                Prayer.entries.forEach { prayer ->
                    val key = "$day/$prayer/done"
                    Pill(ar.tr(prayer.english, prayer.arabic), "check$prayer", p[key] != null) {
                        counter.practice { it.toggle(key) }
                    }
                }
            }
            val key = "rest/$day"
            val pause = p[key]
            Options {
                for (reason in listOf("grace", "exempt")) {
                    val label = if (reason == "grace") ar.tr("Grace day", "يوم سماح") else ar.tr("Exempt", "عذر")
                    Pill(label, reason, pause == reason) { counter.practice { it.put(key, if (it[key] == reason) null else reason) } }
                }
            }
            Note(ar, ar.tr("A pause bridges an incomplete day without adding a prayer or points. Tap again to undo.",
                "يحفظ التعليق تتابعك في يوم غير مكتمل دون إضافة صلاة أو نقاط. اضغط مجددًا للتراجع."))
        }
        Panel {
            Heading(ar, ar.tr("Voluntary goal", "هدف النوافل"))
            val options = listOf("witr" to ar.tr("Witr", "الوتر"), "duha" to ar.tr("Duha", "الضحى"),
                "night" to ar.tr("Night prayer", "قيام الليل"))
            Options {
                options.forEach { (value, label) ->
                    Pill(label, "vol$value", p["voluntary"] == value) {
                        counter.practice { it.put("voluntary", if (it["voluntary"] == value) null else value) }
                    }
                }
            }
            p["voluntary"]?.takeIf { it != "none" }?.let { v ->
                val key = "$day/day/$v"
                Pill(ar.tr("Done", "تم") + " · " + day.toString().digits(ar), "volDone", p[key] != null) {
                    counter.practice { it.toggle(key) }
                }
            }
        }
        Panel {
            Heading(ar, ar.tr("Makeup goal", "هدف القضاء"))
            Note(ar, ar.tr("Set your own total. This counter is separate from individual prayer log entries.",
                "حدّد عددًا بنفسك. هذا العداد مستقل عن علامات القضاء في سجل الصلاة."))
            Field(ar, ar.tr("Total", "العدد الكلي"), "missed", amount, 6) { amount = it.asciiDigits() }
            val n = amount.toLongOrNull()
            if (n != null && n in made..999999L && n != missed) Pill(ar.tr("Set total", "تحديد العدد"), "saveMissed", true) {
                counter.practice { if (n >= it.count("made")) it.put("missed", n.toString()) else it }
            }
            if (missed > 0) {
                Heading(ar, "$made / $missed".digits(ar))
                Meter(made.toFloat() / missed)
                Options {
                    Pill("+ 1", "makeupPlus", true) { counter.practice { it.step("made", it.count("missed")) } }
                    if (made > 0) Pill("− 1", "makeupMinus", false) {
                        counter.practice { it.put("made", (it.count("made") - 1).coerceAtLeast(0).toString()) }
                    }
                }
            }
        }
    }
}
