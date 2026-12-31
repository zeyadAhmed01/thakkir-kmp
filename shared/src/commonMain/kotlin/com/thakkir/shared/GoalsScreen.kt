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

@Composable
internal fun Note(ar: Boolean, text: String) {
    BasicText(text, style = typeStyle(ar, 15, Muted))
}

@Composable
internal fun Heading(ar: Boolean, text: String) {
    BasicText(text, style = typeStyle(ar, 19, Teal, true))
}

@Composable
internal fun Meter(value: Float) {
    Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(6.dp)).background(LocalPalette.current.wash)) {
        Box(Modifier.fillMaxWidth(value.coerceIn(0f, 1f)).fillMaxHeight().background(Teal))
    }
}

private fun TaskKind.label(ar: Boolean) = when (this) {
    TaskKind.General -> ar.tr("General", "عامة")
    TaskKind.Tasbeeh -> ar.tr("Tasbeeh", "تسبيح")
    TaskKind.Quran -> ar.tr("Quran", "قرآن")
    TaskKind.Adhkar -> ar.tr("Adhkar", "أذكار")
}

@Composable
internal fun GoalCard(ar: Boolean, p: Practice, counter: SebhaCounter, goal: Goal, day: LocalDate, archive: Boolean = true) {
    val value = goal.progress(p, day)
    val id = goal.id
    val hidden = p["archived/$id"] != null
    Panel {
        Heading(ar, goal.title)
        Note(ar, goal.kind.label(ar) + "  ·  " + if (goal.daily) ar.tr("Daily", "يومية") else ar.tr("Across range", "خلال المدة"))
        Note(ar, ("${goal.start}  –  ${goal.end}").digits(ar))
        BasicText("$value / ${goal.target}".digits(ar), Modifier.testTag("progress$id"), style = typeStyle(ar, 20, Ink, true))
        Meter(value.toFloat() / goal.target)
        Options {
            if (goal.active(day) && !hidden) {
                if (value < goal.target) {
                    Pill("+ 1", "advance$id", true) { counter.practice { it.advance(goal, day, 1) } }
                    if (goal.target - value > 1) Pill(ar.tr("Complete", "إتمام"), "finish$id", false) {
                        counter.practice { it.advance(goal, day, goal.target) }
                    }
                } else Note(ar, ar.tr("Completed ✓", "اكتملت ✓"))
                if (value > 0) Pill("− 1", "undo$id", false) { counter.practice { it.advance(goal, day, -1) } }
            }
            if (archive) Pill(if (hidden) ar.tr("Restore", "استعادة") else ar.tr("Archive", "أرشفة"), "archive$id", false) {
                counter.practice { it.toggle("archived/$id") }
            }
        }
    }
}

@Composable
internal fun Tasks(ar: Boolean, p: Practice, counter: SebhaCounter, today: LocalDate, close: () -> Unit) {
    var creating by remember { mutableStateOf(false) }
    var all by remember { mutableStateOf(false) }
    var day by remember(today) { mutableStateOf(today) }
    val visible = p.goals().filter { all || (it.active(day) && p["archived/${it.id}"] == null) }
    if (creating) {
        var title by remember { mutableStateOf("") }
        var from by remember { mutableStateOf(today.toString()) }
        var until by remember { mutableStateOf(today.shift(6).toString()) }
        var amount by remember { mutableStateOf("1") }
        var daily by remember { mutableStateOf(true) }
        var kind by remember { mutableStateOf(TaskKind.General) }
        Sheet(ar.tr("New task", "مهمة جديدة"), ar, { creating = false }) {
            Field(ar, ar.tr("Title", "العنوان"), "taskTitle", title, 100) { title = it }
            Options {
                TaskKind.entries.forEach { k ->
                    Pill(k.label(ar), "type$k", kind == k) { kind = k }
                }
            }
            Field(ar, ar.tr("Target", "الهدف"), "taskTarget", amount, 6) { amount = it.asciiDigits() }
            Options {
                Pill(ar.tr("Daily", "يومية"), "daily", daily) { daily = true }
                Pill(ar.tr("Across range", "خلال المدة"), "range", !daily) { daily = false }
            }
            Note(ar, if (daily) ar.tr("A fresh counter at Fajr each day.", "يبدأ العداد من الصفر كل فجر.")
                else ar.tr("One total for the entire period.", "عداد واحد طوال المدة."))
            Field(ar, ar.tr("Start", "البداية") + " · YYYY-MM-DD", "from", from, 10) { from = it.asciiDigits() }
            Field(ar, ar.tr("End", "النهاية") + " · YYYY-MM-DD", "until", until, 10) { until = it.asciiDigits() }
            val goal = runCatching { Goal(Clock.System.now().toEpochMilliseconds().toString(),
                dateOf(from), dateOf(until), amount.toInt(), kind, daily, title.trim()) }.getOrNull()
            if (goal != null) Pill(ar.tr("Save task", "حفظ المهمة"), "saveTask", true) {
                counter.practice { it.put("task/${goal.id}", goal.encode()) }
                all = !goal.active(today)
                day = today
                creating = false
            } else Note(ar, ar.tr("Enter a title, positive target and valid dates.", "أدخل عنوانًا وهدفًا موجبًا وتاريخين صحيحين."))
        }
        return
    }
    Sheet(ar.tr("Tasks", "المهام"), ar, close) {
        Options {
            Pill(ar.tr("+ Task", "+ مهمة"), "addTask", true) { creating = true }
            Pill(ar.tr("All & archived", "الكل والأرشيف"), "allTasks", all) { all = !all }
        }
        Heading(ar, day.toString().digits(ar))
        Options {
            Pill(ar.tr("Previous", "السابق"), "prevTask", false) { if (day.year > 1900) day = day.shift(-1) }
            if (day < today) Pill(ar.tr("Today", "اليوم"), "taskToday", false) { day = today }
        }
        if (visible.isEmpty()) Note(ar, ar.tr("No tasks here yet. Add a goal or view all dates.",
            "لا توجد مهام هنا. أضف هدفًا أو اعرض كل التواريخ."))
        visible.sortedByDescending { it.id }.forEach { task -> GoalCard(ar, p, counter, task, day) }
    }
}

@Composable
internal fun Khatmah(ar: Boolean, p: Practice, counter: SebhaCounter, today: LocalDate, library: Library, close: () -> Unit) {
    val plan = p.plan
    var setup by remember { mutableStateOf(plan == null) }
    var days by remember { mutableStateOf("30") }
    var start by remember { mutableStateOf(today.toString()) }
    var page by remember(plan) { mutableStateOf((plan?.page ?: 0).toString()) }
    var ref by remember { mutableStateOf<String?>(null) }
    val chapters = (library as? Library.Loaded)?.chapters
    val reading = ref
    if (reading != null && chapters != null) {
        key(reading) {
            Reader(ar, reading, p, chapters, counter, { ref = it }, { ref = null })
        }
        return
    }
    Sheet(ar.tr("Khatmah", "الختمة"), ar, close) {
        Heading(ar, ar.tr("Completed readings", "الختمات المكتملة") + "  ·  " + p.count("rounds").toString().digits(ar))
        if (setup || plan == null) {
            Field(ar, ar.tr("Start", "البداية") + " · YYYY-MM-DD", "planStart", start, 10) { start = it.asciiDigits() }
            Field(ar, ar.tr("Days (1–604)", "عدد الأيام (١–٦٠٤)"), "days", days, 3) { days = it.asciiDigits() }
            Options {
                listOf(7, 15, 30, 60).forEach { n ->
                    Pill(n.toString().digits(ar), "days$n", days == n.toString()) { days = n.toString() }
                }
            }
            if (plan != null) Note(ar, ar.tr("A new plan replaces the current page. Completed readings are kept.",
                "تستبدل الخطة الجديدة موضعك الحالي وتحتفظ بالختمات المكتملة."))
            val candidate = runCatching { Plan(dateOf(start), days.toInt(), 0) }.getOrNull()
            Options {
                if (candidate != null) Pill(ar.tr("Start plan", "بدء الخطة"), "startPlan", true) {
                    counter.practice { it.put("plan", candidate.encode()) }
                    setup = false
                }
                if (plan != null) Pill(ar.tr("Cancel", "إلغاء"), "cancelPlan", false) { setup = false }
            }
        } else {
            val target = plan.target(today)
            Panel {
                Note(ar, "${plan.start}  –  ${plan.end}".digits(ar))
                BasicText("${plan.page} / 604".digits(ar), Modifier.testTag("planPage"), style = typeStyle(ar, 28, Teal, true))
                Meter(plan.page / 604f)
                Heading(ar, when {
                    plan.page == 604 -> ar.tr("Completed ✓", "ختمة مكتملة ✓")
                    today < plan.start -> ar.tr("Scheduled", "تبدأ قريبًا")
                    plan.page >= target -> ar.tr("On track", "أتممت ورد اليوم")
                    else -> ar.tr("Today’s pages", "ورد اليوم") + "  " + "${plan.page + 1} – $target".digits(ar)
                })
                if (plan.page < 604 && chapters != null && today >= plan.start) {
                    Pill(ar.tr("Open next page", "فتح الصفحة التالية"), "readPlan", true) {
                        for ((s, chapter) in chapters.withIndex()) {
                            val index = chapter.verses.indexOfFirst { it.page == plan.page + 1 }
                            if (index >= 0) {
                                ref = "${s + 1}:${index + 1}"
                                break
                            }
                        }
                    }
                }
            }
            Note(ar, ar.tr("Confirm the last page you finished. Verse marks in the reader are separate.",
                "أكّد آخر صفحة أتممتها. علامات الآيات في القارئ مستقلة."))
            if (today >= plan.start) {
                Field(ar, ar.tr("Last page (0–604)", "آخر صفحة (٠–٦٠٤)"), "lastPage", page, 3) { page = it.asciiDigits() }
                Options {
                    val n = page.toIntOrNull()
                    if (n != null && n in 0..604 && n != plan.page) Pill(ar.tr("Save", "حفظ"), "record", true) {
                        counter.practice { if (it.plan == plan) it.recordPage(n, today) else it }
                    }
                    if (target > plan.page) Pill(ar.tr("Finish today’s pages", "أتممت ورد اليوم"), "finishPages", true) {
                        counter.practice { if (it.plan == plan) it.recordPage(target, today) else it }
                    }
                }
            }
            Pill(ar.tr("New plan", "خطة جديدة"), "newPlan", false) { setup = true }
        }
    }
}
