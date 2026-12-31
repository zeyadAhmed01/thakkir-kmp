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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import kotlinx.coroutines.flow.*

private fun String.searchKey() = lowercase().replace(Regex("[أإآٱ]"), "ا")
    .replace(Regex("[^a-z0-9ء-ي]"), "").replace("aa", "a").replace("ee", "i").replace("oo", "u")

@Composable
internal fun QuranScreen(ar: Boolean, p: Practice, counter: SebhaCounter, library: Library) {
    var reader by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var marks by remember { mutableStateOf(false) }
    val indexState = rememberLazyListState()
    val uri = LocalUriHandler.current
    val bookmarks = p.entries.keys.filter { it.startsWith("bookmark/") }.map { it.substringAfter('/') }
    val progress = remember(p, library) {
        val chapters = (library as? Library.Loaded)?.chapters.orEmpty()
        val pages = BooleanArray(605) { true }
        var completed = 0
        var read = 0
        chapters.forEachIndexed { s, chapter ->
            var complete = true
            chapter.verses.forEachIndexed { v, verse ->
                if (p["read/${s+1}:${v+1}"] == null) {
                    pages[verse.page] = false
                    complete = false
                } else read++
            }
            if (complete) completed++
        }
        Triple(read, pages.count { it } - 1, completed)
    }
    val (total, pagesRead, surahsRead) = progress
    val last = p["last"]
    Page(ar.tr("Quran", "القرآن الكريم"), ar) {
        if (library !is Library.Loaded) {
            BasicText(if (library == Library.Error) ar.tr("Text verification failed. Reinstall a verified copy.",
                "تعذر التحقق من المصحف. أعد تثبيت نسخة موثوقة.") else "…", style = typeStyle(ar, 18))
            return@Page
        }
        val chapters = library.chapters
        reader?.let { ref ->
            key(ref) { Reader(ar, ref, p, chapters, counter, { reader = it }, { reader = null }) }
        }
        Spacer(Modifier.height(1.dp))
        Panel {
            BasicText(ar.tr("Verses read", "الآيات المقروءة") + "   " + "$total / 6236".digits(ar), style = typeStyle(ar, 17, Teal, true))
            Box(Modifier.fillMaxWidth().height(4.dp).background(LocalPalette.current.wash)) {
                Box(Modifier.fillMaxWidth(total / 6236f).fillMaxHeight().background(Teal))
            }
            BasicText((ar.tr("Pages ", "الصفحات ") + "$pagesRead / 604    ·    " +
                ar.tr("Surahs ", "السور ") + "$surahsRead / 114").digits(ar), style = typeStyle(ar, 14, Muted))
            Options {
                if (last != null) Pill(ar.tr("Resume", "متابعة") + " " + last.digits(ar), "resume", true) { reader = last }
                Pill(if (marks) ar.tr("All surahs", "كل السور") else ar.tr("Bookmarks", "العلامات") +
                    " (${bookmarks.size})".digits(ar), "bookmarks", marks) { marks = !marks }
            }
        }
        if (!marks) Field(ar, ar.tr("Surah name, number or verse (2:255)", "اسم السورة أو رقمها أو الآية (٢:٢٥٥)"),
            "search", query) { query = it }
        val q = query.trim().map { if (it.isDigit()) it.digitToInt().digitToChar() else it }.joinToString("")
        val refs = when {
            marks -> bookmarks
            validRef(q) -> listOf(q)
            else -> chapters.mapIndexedNotNull { i, s ->
                if (q.isBlank() || q.toIntOrNull() == i+1 || (q.searchKey().isNotBlank() && q.none { it == ':' } &&
                        (s.name.searchKey().contains(q.searchKey()) || s.latin.searchKey().contains(q.searchKey()))))
                    "${i+1}:1" else null
            }
        }
        LaunchedEffect(query, marks) { indexState.scrollToItem(0) }
        if (refs.isEmpty()) BasicText(if (marks) ar.tr("No bookmarks yet", "لا توجد علامات بعد")
            else ar.tr("No matching surah", "لا توجد سورة مطابقة"), style = typeStyle(ar, 16, Muted))
        LazyColumn(Modifier.weight(1f), state = indexState, verticalArrangement = Arrangement.spacedBy(7.dp)) {
            items(refs, key = { it }) { ref ->
                val n = ref.substringBefore(':').toInt()
                val s = chapters[n-1]
                val label = if (marks || validRef(q)) ref else n.toString()
                Choice(ar, label.digits(ar) + "  ·  " + ar.tr(s.latin, s.name), "surah$ref",
                    ar.tr(s.name, s.latin) + "  ·  " + s.verses.size.toString().digits(ar) + ar.tr(" verses", " آية")) {
                    reader = ref
                }
            }
        }
        BasicText("Tanzil Project  ·  tanzil.net  ↗", Modifier.testTag("source").clickable {
            runCatching { uri.openUri("https://tanzil.net/") }
        }.padding(9.dp), style = typeStyle(false, 14, Teal, true))
    }
}

@Composable
internal fun Reader(ar: Boolean, start: String, p: Practice, chapters: List<Surah>, counter: SebhaCounter,
    jump: (String) -> Unit, close: () -> Unit) {
    val number = start.substringBefore(':').toInt()
    val chapter = chapters[number - 1]
    val scroll = rememberLazyListState(start.substringAfter(':').toInt() - 1)
    var font by remember { mutableIntStateOf(26) }
    LaunchedEffect(scroll) {
        snapshotFlow { if (scroll.isScrollInProgress) null else scroll.firstVisibleItemIndex }
            .filterNotNull().distinctUntilChanged().collect { index ->
                val ref = "$number:${(index + 1).coerceAtMost(chapter.verses.size)}"
                counter.practice { it.put("last", ref) }
            }
    }
    Dialog(close, DialogProperties(usePlatformDefaultWidth = false)) {
        Page(ar.tr(chapter.latin, chapter.name), ar, close) {
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Pill("−", "smaller", false) { font = (font - 2).coerceAtLeast(18) }
                Pill("+", "larger", false) { font = (font + 2).coerceAtMost(40) }
                BasicText(ar.tr("Page ", "صفحة ") + chapter.verses[scroll.firstVisibleItemIndex.coerceAtMost(chapter.verses.lastIndex)].page.toString().digits(ar),
                    style = typeStyle(ar, 15, Muted))
            }
            LazyColumn(Modifier.weight(1f), state = scroll, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                itemsIndexed(chapter.verses) { i, verse ->
                    val ref = "$number:${i+1}"
                    val marked = p["bookmark/$ref"] != null
                    val read = p["read/$ref"] != null
                    Panel {
                        BasicText(ref.digits(ar), style = typeStyle(ar, 15, Teal, true))
                        BasicText(verse.text, Modifier.fillMaxWidth().testTag("verse$ref"),
                            style = typeStyle(true, font).copy(textDirection = TextDirection.Rtl,
                                textAlign = TextAlign.Right, lineHeight = (font * 2).sp))
                        Options {
                            Pill(if (marked) ar.tr("Saved ✓", "محفوظة ✓") else ar.tr("Bookmark", "حفظ"),
                                "bookmark$ref", marked) { counter.practice { it.toggle("bookmark/$ref") } }
                            Pill(if (read) ar.tr("Read ✓", "قرأت ✓") else ar.tr("Mark read", "تمت القراءة"),
                                "read$ref", read) { counter.practice { it.toggle("read/$ref").put("last", ref) } }
                        }
                    }
                }
                item {
                    if (number < 114) Pill(ar.tr("Next surah", "السورة التالية"), "nextSurah", true) { jump("${number+1}:1") }
                    Spacer(Modifier.height(20.dp))
                }
            }
        }
    }
}
