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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection

internal data class Dhikr(val id: Int, val text: String, val goal: Int, val source: String = "")

private fun Practice.personal(prefix: String): List<Dhikr> = entries.filterKeys { it.startsWith("$prefix/") }.map {
    val id = it.key.substringAfter('/').toInt()
    Dhikr(id, it.value, this["goal/$id"]?.toInt() ?: 1)
}.sortedBy { it.id }

private val afterPrayer = listOf(
    Dhikr(1, "أستغفر الله", 3, "مسلم 591"),
    Dhikr(2, "اللهم أنت السلام ومنك السلام تباركت يا ذا الجلال والإكرام", 1, "مسلم 591"),
    Dhikr(3, "سبحان الله", 33, "مسلم 597"),
    Dhikr(4, "الحمد لله", 33, "مسلم 597"),
    Dhikr(5, "الله أكبر", 33, "مسلم 597"),
    Dhikr(6, "لا إله إلا الله وحده لا شريك له، له الملك وله الحمد وهو على كل شيء قدير", 1, "مسلم 597"),
)

@Composable
private fun AddDhikr(ar: Boolean, personal: Boolean, counter: SebhaCounter, close: () -> Unit) {
    var text by remember { mutableStateOf("") }
    var goal by remember { mutableStateOf("33") }
    Sheet(ar.tr("New dhikr", "ذكر جديد"), ar, close) {
        Field(ar, ar.tr("Text", "النص"), "newText", text, 300) { text = it }
        Field(ar, ar.tr("Goal (1–9999)", "الهدف (١–٩٩٩٩)"), "newGoal", goal, 4) { goal = it }
        val target = goal.toIntOrNull()
        if (text.isNotBlank() && target != null && target in 1..9999) {
            Pill(ar.tr("Add", "إضافة"), "addNew", true) {
                val label = text.trim()
                counter.practice { old ->
                    val id = (19..9999).firstOrNull { old["name/$it"] == null && old["custom/$it"] == null }
                        ?: return@practice old
                    val next = old.put("goal/$id", target.toString())
                    if (personal) next.put("custom/$id", label)
                    else next.put("name/$id", label).put("selected", id.toString())
                }
                close()
            }
        }
    }
}

@Composable
internal fun ChooseBeads(ar: Boolean, p: Practice, counter: SebhaCounter, base: Long, close: () -> Unit) {
    var add by remember { mutableStateOf(false) }
    val selected = p.selected
    var goal by remember { mutableStateOf(p["goal/$selected"] ?: if (selected == "13") "1" else "100") }
    if (add) AddDhikr(ar, false, counter) { close() }
    else Sheet(ar.tr("My Sebha", "مسبحتي"), ar, close) {
        Field(ar, ar.tr("Current goal", "الهدف الحالي"), "goal", goal, 4) { goal = it }
        Options {
            if ((goal.toIntOrNull() ?: 0) in 1..9999) Pill(ar.tr("Save goal", "حفظ الهدف"), "saveGoal", true) {
                counter.practice { it.put("goal/$selected", goal.toInt().toString()) }
                close()
            }
            Pill(ar.tr("+ New dhikr", "+ ذكر جديد"), "newDhikr", false) { add = true }
        }
        val day = currentDay(p.place)
        val tasks = p.goals().filter { it.kind == TaskKind.Tasbeeh && it.active(day) && p["archived/${it.id}"] == null }
        if (tasks.isNotEmpty()) {
            Heading(ar, ar.tr("Tasbeeh tasks", "مهام التسبيح"))
            tasks.forEach { GoalCard(ar, p, counter, it, day, archive = false) }
        }
        (p.personal("name") + beads).forEach { item ->
            val id = item.id.toString()
            val n = if (id == "3") base else p.count("counter/$id")
            val target = p["goal/$id"] ?: item.goal.toString()
            Choice(ar, item.text, "bead$id", "$n / $target".digits(ar), id == selected) {
                counter.practice { it.put("selected", id) }
                close()
            }
        }
    }
}

@Composable
internal fun AdhkarScreen(ar: Boolean, p: Practice, counter: SebhaCounter, library: Library) {
    val date = currentDay(p.place)
    var group by remember { mutableStateOf("am") }
    var add by remember { mutableStateOf(false) }
    val daily = group == "am" || group == "pm"
    val items = when {
        group == "custom" -> p.personal("custom")
        !daily -> afterPrayer
        library !is Library.Loaded -> emptyList()
        else -> listOf(Dhikr(1, library.chapters[1].verses[254].text, 1, "البقرة ٢٥٥")) +
            (112..114).map { s ->
                val chapter = library.chapters[s - 1]
                Dhikr(s - 110, chapter.verses.joinToString(" ۝ ") { it.text }, 3, chapter.name)
            } + if (group == "am") morning else evening
    }
    val prefix = "$date/$group/d"
    val done = items.count { p.count(prefix + it.id) >= it.goal }
    if (add) AddDhikr(ar, true, counter) { add = false }
    Page(ar.tr("Adhkar", "الأذكار") + "   " + "$done / ${items.size}".digits(ar), ar) {
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            val groups = listOf("am" to ar.tr("Morning", "الصباح"), "pm" to ar.tr("Evening", "المساء"),
                "custom" to ar.tr("My list", "أذكاري")) + Prayer.entries.map {
                it.name to ar.tr("After " + it.english, "بعد " + it.arabic)
            }
            groups.forEach { (id, label) -> Pill(label, "group$id", group == id) { group = id } }
        }
        if (group == "custom") Pill(ar.tr("+ New dhikr", "+ ذكر جديد"), "newDhikr", false) { add = true }
        if (daily && library !is Library.Loaded) BasicText(if (library == Library.Error)
            ar.tr("Quran integrity check failed", "تعذر التحقق من المصحف") else "…", style = typeStyle(ar, 16))
        key(group, date) {
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 18.dp)) {
                items(items, key = { it.id }) { d ->
                    val id = prefix + d.id
                    val n = p.count(id)
                    val completed = n >= d.goal
                    Panel {
                        if (d.source.isNotEmpty()) BasicText(d.source, style = typeStyle(true, 15, Teal, true))
                        BasicText(d.text, Modifier.fillMaxWidth(), style = typeStyle(true, 23).copy(
                            lineHeight = 43.sp, textDirection = TextDirection.Rtl, textAlign = TextAlign.Right))
                        Box(Modifier.fillMaxWidth().height(4.dp).background(LocalPalette.current.wash)) {
                            Box(Modifier.fillMaxWidth((n.toFloat() / d.goal).coerceIn(0f, 1f)).fillMaxHeight().background(Teal))
                        }
                        Options {
                            Pill((if (completed) "✓ " else "+  ") + "$n / ${d.goal}".digits(ar), "dhikr${d.id}", !completed) {
                                counter.practice { it.step(id, d.goal.toLong()) }
                            }
                            if (n > 0) Pill(ar.tr("Reset", "تصفير"), "clear${d.id}", false) { counter.practice { it.put(id, null) } }
                        }
                    }
                }
            }
        }
    }
}
