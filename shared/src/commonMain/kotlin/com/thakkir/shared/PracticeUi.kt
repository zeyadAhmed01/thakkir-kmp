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

import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.*

internal fun Boolean.tr(en: String, ar: String) = if (this) ar else en

@Composable
internal fun Page(title: String, ar: Boolean, close: (() -> Unit)? = null, body: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().background(Surface).safeDrawingPadding().imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically) {
            BasicText(title, Modifier.weight(1f).semantics { heading() }, style = typeStyle(ar, 25, Teal, true))
            if (close != null) Pill(ar.tr("Back", "عودة"), "closePage", false, close)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(LocalPalette.current.line))
        Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().weight(1f).padding(horizontal = 15.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp), content = body)
    }
}

@Composable
internal fun Sheet(title: String, ar: Boolean, close: () -> Unit, scrollKey: Any? = Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(close, DialogProperties(usePlatformDefaultWidth = false)) {
        Page(title, ar, close) {
            val position = rememberScrollState()
            val focus = androidx.compose.ui.platform.LocalFocusManager.current
            if (scrollKey != Unit) LaunchedEffect(scrollKey) {
                focus.clearFocus(force = true)
                position.scrollTo(0)
            }
            Column(Modifier.fillMaxSize().verticalScroll(position).padding(vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
        }
    }
}

@Composable
internal fun Panel(body: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().background(LocalPalette.current.card, RoundedCornerShape(20.dp)).padding(15.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp), content = body)
}

@Composable
internal fun Options(body: @Composable FlowRowScope.() -> Unit) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp), content = body)
}

@Composable
internal fun Field(ar: Boolean, label: String, tag: String, value: String, limit: Int = 40, change: (String) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        BasicText(label, style = typeStyle(ar, 14, Muted))
        BasicTextField(value, { if (it.length <= limit) change(it) },
            Modifier.fillMaxWidth().testTag(tag).semantics { contentDescription = label }.heightIn(min = 48.dp)
                .background(LocalPalette.current.card, RoundedCornerShape(13.dp))
                .border(1.dp, LocalPalette.current.line, RoundedCornerShape(13.dp)).padding(12.dp),
            textStyle = typeStyle(ar, 17), cursorBrush = SolidColor(Teal), singleLine = true)
    }
}

@Composable
internal fun Choice(ar: Boolean, title: String, tag: String, note: String = "", selected: Boolean = false, click: () -> Unit) {
    Row(Modifier.fillMaxWidth().testTag(tag).clip(RoundedCornerShape(16.dp))
        .background(if (selected) LocalPalette.current.wash else LocalPalette.current.card)
        .semantics { if (selected) this.selected = true }
        .clickable(role = Role.Button, onClick = click).padding(horizontal = 15.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            BasicText(title, style = typeStyle(ar, 18, if (selected) Teal else Ink, true))
            if (note.isNotEmpty()) BasicText(note, style = typeStyle(ar, 14, Muted))
        }
        BasicText(if (selected) "✓" else ar.tr("›", "‹"), Modifier.clearAndSetSemantics {}, style = typeStyle(ar, 21, Teal, true))
    }
}

@Composable
internal fun currentDay(place: Place): LocalDate {
    val initial = remember(place) { runCatching { prayerDay(place = place).operationalDate }.getOrNull() }
    val day by produceState(initial, place) {
        while (true) {
            val now = Clock.System.now()
            value = runCatching { prayerDay(now, place).operationalDate }.getOrNull()
            kotlinx.coroutines.delay(60000L - now.toEpochMilliseconds() % 60000L)
        }
    }
    return day ?: Clock.System.now().toLocalDateTime(place.zone).date
}
