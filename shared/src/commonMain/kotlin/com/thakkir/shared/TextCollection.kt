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
import kotlinx.coroutines.*

private val prayerVerses = listOf(
    "2:127", "2:128", "2:201", "2:250", "2:285", "2:286", "3:8", "3:9", "3:16", "3:38",
    "3:53", "3:147", "3:191", "3:192", "3:193", "3:194", "7:23", "7:89", "7:126", "10:85",
    "14:40", "14:41", "17:24", "18:10", "20:114", "21:83", "21:87", "21:89", "23:29", "23:109",
    "23:118", "25:65", "25:74", "27:19", "28:24", "40:7", "40:8", "46:15", "59:10", "66:8",
)

@Composable
internal fun TextCollection(ar: Boolean, dua: Boolean, p: Practice, counter: SebhaCounter, device: Device, close: () -> Unit) {
    var tab by remember { mutableStateOf(if (dua) "q" else "b") }
    var query by remember { mutableStateOf("") }
    var favorites by remember { mutableStateOf(false) }
    var ready by remember { mutableStateOf(false) }
    var books by remember { mutableStateOf<Books?>(null) }
    var opened by remember { mutableStateOf<Saying?>(null) }
    val chapters = (device.library as? Library.Loaded)?.chapters
    LaunchedEffect(Unit) {
        books = device.planner.loadBooks()
        ready = true
    }
    val corpus = remember(books, tab, chapters) {
        if (tab == "q") prayerVerses.mapNotNull { ref ->
            val surah = chapters?.get(ref.substringBefore(':').toInt() - 1) ?: return@mapNotNull null
            Saying(ref, 0, surah.verses[ref.substringAfter(':').toInt() - 1].text)
        } else {
            val rows = books?.items(tab).orEmpty()
            if (!dua) rows else rows.filter { it.section == if (tab == "b") 80 else 48 }
        }
    }
    val name = when (tab) {
        "q" -> ar.tr("Quran", "القرآن")
        "b" -> ar.tr("Sahih al-Bukhari", "صحيح البخاري")
        else -> ar.tr("Sahih Muslim", "صحيح مسلم")
    }
    val position = rememberLazyListState()
    val marks = remember(p) { p.entries.keys.filter { it.startsWith("fav/") }.toSet() }
    val rows by produceState<List<Saying>?>(null, corpus, query, favorites, marks) {
        value = null
        val text = query.trim().searchArabic()
        if (text.isNotEmpty()) delay(180)
        val key = tab
        value = withContext(Dispatchers.Default) {
            corpus.filter { row ->
                ensureActive()
                (!favorites || "fav/$key${row.id}" in marks) && when {
                    text.isEmpty() -> true
                    text.first().isDigit() -> row.id == text
                    else -> row.text.searchArabic().contains(text)
                }
            }
        }
    }
    LaunchedEffect(tab, query, favorites) { position.scrollToItem(0) }
    val current = opened
    if (current != null) {
        val source = "$name  ·  ${current.id}".digits(ar)
        val id = "fav/$tab${current.id}"
        val share = current.text + "\n\n" + source + if (tab == "q") "\nTanzil Project · https://tanzil.net" else ""
        Sheet(source, ar, { opened = null }) {
            Options {
                Pill(ar.tr("Favorite", "مفضلة"), "favorite", p[id] != null) { counter.practice { it.toggle(id) } }
                Pill(ar.tr("Copy", "نسخ"), "copyPassage", false) { device.planner.copyText(share) }
                Pill(ar.tr("Share", "مشاركة"), "sharePassage", false) { device.planner.share(share) }
            }
            Panel {
                paragraphs(current.text).forEach { Passage(it) }
                Note(ar, source)
                if (tab == "q") {
                    val uri = androidx.compose.ui.platform.LocalUriHandler.current
                    BasicText("Tanzil Project · tanzil.net ↗", Modifier.clickable { runCatching { uri.openUri("https://tanzil.net/") } },
                        style = typeStyle(ar, 15, Teal, true))
                }
            }
        }
        return
    }
    Dialog(close, DialogProperties(usePlatformDefaultWidth = false)) {
        Page(if (dua) ar.tr("Supplications", "الأدعية") else ar.tr("Hadith", "الحديث"), ar, close) {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val labels = mapOf("q" to ar.tr("Quran", "القرآن"), "b" to ar.tr("Bukhari", "البخاري"),
                    "m" to ar.tr("Muslim", "مسلم"))
                labels.forEach { (id, label) ->
                    if (id != "q" || dua) Pill(label, "book$id", tab == id) { tab = id; query = "" }
                }
                Pill(if (favorites) ar.tr("All", "الكل") else ar.tr("★ Saved", "★ المفضلة"), "favorites", favorites) { favorites = !favorites }
            }
            Field(ar, ar.tr("Arabic words or reference number", "ابحث بالنص العربي أو الرقم"), "lookup", query, 100) { query = it }
            val failed = if (tab == "q") device.library == Library.Error else ready && books == null
            if (failed) {
                Note(ar, ar.tr("Offline text could not be verified.", "تعذّر التحقق من النص."))
                return@Page
            }
            val matches = rows
            if (matches == null || (tab != "q" && !ready) || (tab == "q" && chapters == null)) {
                Note(ar, ar.tr("Loading…", "جارٍ التحميل…"))
                return@Page
            }
            Note(ar, name + "  ·  " + matches.size.toString().digits(ar) +
                if (favorites) ar.tr(" favorites", " من المفضلة") else "")
            if (matches.isEmpty()) Note(ar, ar.tr("No matches in this collection.", "لا توجد نتائج في هذا الكتاب."))
            LazyColumn(Modifier.weight(1f), state = position, verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 15.dp)) {
                items(matches, key = { it.id }) { item ->
                    val saved = "fav/$tab${item.id}" in marks
                    Column(Modifier.fillMaxWidth().testTag("text$tab${item.id}").clip(RoundedCornerShape(18.dp))
                        .background(LocalPalette.current.card).clickable { opened = item }.padding(16.dp)) {
                        Heading(ar, item.id.digits(ar) + if (saved) "   ★" else "")
                        BasicText(item.text.take(240), maxLines = 3, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            style = typeStyle(true, 18).copy(textDirection = TextDirection.Rtl, lineHeight = 34.sp))
                    }
                }
            }
        }
    }
}

private fun paragraphs(text: String): List<String> = buildList {
    var start = 0
    while (text.length - start > 2600) {
        val stop = text.lastIndexOf(' ', start + 2600).takeIf { it > start }?.plus(1) ?: start + 2600
        add(text.substring(start, stop))
        start = stop
    }
    add(text.substring(start))
}

@Composable
private fun Passage(text: String) {
    BasicText(text, Modifier.fillMaxWidth(), style = typeStyle(true, 22).copy(
        textDirection = TextDirection.Rtl, textAlign = TextAlign.Right, lineHeight = 42.sp))
}
