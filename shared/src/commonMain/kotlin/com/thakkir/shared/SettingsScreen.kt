package com.thakkir.shared

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.thakkir.shared.data.*

sealed interface Transfer {
    data object Idle : Transfer
    data object Busy : Transfer
    data class Preview(val review: Review) : Transfer
    enum class Result : Transfer { Invalid, Failure, Exported, Restored, Reverted, Changed }
}
enum class BackupAction { Export, Import, Undo, Apply, Cancel }

private fun Theme.label(ar: Boolean) = when (this) {
    Theme.System -> if (ar) "النظام" else "System"
    Theme.Light -> if (ar) "فاتح" else "Light"
    Theme.Dark -> if (ar) "داكن" else "Dark"
}

@Composable
private fun Group(ar: Boolean, title: String, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(21.dp)
    BasicText(title, Modifier.padding(start = 5.dp, top = 16.dp, bottom = 7.dp).semantics { heading() },
        style = typeStyle(ar, 17, Ink, true))
    Column(Modifier.fillMaxWidth().clip(shape).background(LocalPalette.current.card)
        .border(1.dp, LocalPalette.current.line, shape).padding(6.dp), content = content)
}

@Composable
private fun SettingRow(ar: Boolean, tag: String, title: String, detail: String = "", action: () -> Unit) {
    Row(Modifier.fillMaxWidth().testTag(tag).clip(RoundedCornerShape(14.dp))
        .clickable(role = Role.Button, onClick = action).heightIn(min = 54.dp).padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            BasicText(title, style = typeStyle(ar, 16, Ink, true))
            if (detail.isNotEmpty()) BasicText(detail, style = typeStyle(ar, 14, Muted))
        }
        Canvas(Modifier.size(20.dp).padding(5.dp)) {
            val x = if (ar) size.width else 0f
            val tip = androidx.compose.ui.geometry.Offset(size.width - x, center.y)
            drawLine(Color(0xFF79998D), androidx.compose.ui.geometry.Offset(x, 0f), tip, 2.dp.toPx())
            drawLine(Color(0xFF79998D), tip, androidx.compose.ui.geometry.Offset(x, size.height), 2.dp.toPx())
        }
    }
}

@Composable
internal fun SettingsScreen(
    language: AppLanguage, state: CounterState.Ready, counter: SebhaCounter,
    languagePicker: () -> Unit, allowed: Boolean, permissions: () -> Unit,
    transfer: Transfer, backup: (BackupAction) -> Unit, device: Device,
) {
    val ar = language.rtl
    var about by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    if (about) About(ar, device) { about = false }
    val prefs = state.preferences
    val palette = LocalPalette.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(164.dp)) {
            Skyline(Modifier.matchParentSize())
            BasicText(if (ar) "الإعدادات" else "Settings",
                Modifier.align(Alignment.Center).semantics { heading() },
                style = typeStyle(ar, 28, Paper, true).copy(fontFamily = FontFamily.Serif))
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(16.dp)
                .background(Surface, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)))
        }
        Column(Modifier.widthIn(max = 560.dp).fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .padding(horizontal = 18.dp).padding(bottom = 26.dp)) {
            Group(ar, if (ar) "اللغة والمظهر" else "Language & appearance") {
                SettingRow(ar, "language", if (ar) "لغة التطبيق" else "App language", language.nativeName, languagePicker)
                Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp).height(1.dp).background(palette.line))
                BasicText(if (ar) "المظهر" else "Theme", Modifier.padding(start = 12.dp, top = 10.dp),
                    style = typeStyle(ar, 16, Ink, true))
                Row(Modifier.fillMaxWidth().padding(6.dp).selectableGroup()
                    .background(palette.wash, RoundedCornerShape(16.dp))) {
                    Theme.entries.forEach { mode ->
                        val selected = prefs.theme == mode
                        Box(Modifier.weight(1f).testTag("theme$mode").clip(RoundedCornerShape(16.dp))
                            .background(if (selected) Teal else Color.Transparent)
                            .selectable(selected, role = Role.RadioButton) { counter.theme(mode) }
                            .heightIn(min = 50.dp).padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
                            BasicText(mode.label(ar), style = typeStyle(ar, 15, if (selected) Surface else Ink, selected))
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().testTag("largeText").clip(RoundedCornerShape(14.dp))
                    .toggleable(prefs.largeText, role = Role.Switch, onValueChange = counter::largeText)
                    .heightIn(min = 56.dp).padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    BasicText(if (ar) "تكبير النص" else "Larger text", Modifier.weight(1f),
                        style = typeStyle(ar, 16, Ink, true))
                    Box(Modifier.size(48.dp, 28.dp).background(if (prefs.largeText) Teal else Muted, CircleShape)
                        .padding(4.dp), contentAlignment = if (prefs.largeText) Alignment.CenterEnd else Alignment.CenterStart) {
                        Box(Modifier.size(20.dp).background(Surface, CircleShape))
                    }
                }
            }
            Group(ar, if (ar) "الأذونات" else "Permissions") {
                val status = if (allowed) {
                    if (ar) "مسموح بها" else "Allowed"
                } else if (ar) "غير مفعّلة" else "Off"
                SettingRow(ar, "notificationSettings", if (ar) "الإشعارات" else "Notifications",
                    if (ar) "$status • إعدادات أندرويد" else "$status • Android settings", permissions)
            }
            Group(ar, if (ar) "نسخة احتياطية محلية" else "Local backup") {
                BasicText(if (ar) "ملف JSON غير مشفّر. احفظه في مكان خاص على جهازك."
                    else "The JSON file is unencrypted. Keep it somewhere private on this device.",
                    Modifier.padding(horizontal = 12.dp, vertical = 6.dp), style = typeStyle(ar, 14, Muted))
                if (transfer !is Transfer.Idle && transfer !is Transfer.Preview) {
                    val message = when (transfer) {
                        Transfer.Busy -> if (ar) "جارٍ العمل…" else "Working…"
                        Transfer.Result.Invalid -> if (ar) "ملف غير صالح أو يتجاوز ٢ ميغابايت." else "Invalid backup or file larger than 2 MiB."
                        Transfer.Result.Exported -> if (ar) "تم حفظ النسخة." else "Backup saved."
                        Transfer.Result.Restored -> if (ar) "تم الاستيراد. يمكنك التراجع أدناه." else "Imported. You can undo below."
                        Transfer.Result.Reverted -> if (ar) "تمت استعادة البيانات السابقة." else "Previous data restored."
                        Transfer.Result.Changed -> if (ar) "تغيّرت البيانات. أعد المعاينة." else "Data changed. Preview again."
                        else -> if (ar) "تعذّرت العملية. حاول مرة أخرى." else "Couldn’t finish. Please try again."
                    }
                    BasicText(message, Modifier.testTag("backupStatus").semantics { liveRegion = LiveRegionMode.Polite }
                        .padding(12.dp), style = typeStyle(ar, 15, Teal, true))
                }
                if (transfer != Transfer.Busy) {
                    SettingRow(ar, "export", if (ar) "تصدير نسخة" else "Export backup") { backup(BackupAction.Export) }
                    SettingRow(ar, "import", if (ar) "معاينة واستيراد" else "Preview & import") { backup(BackupAction.Import) }
                    if (state.canUndo) SettingRow(ar, "undo", if (ar) "التراجع عن الاستيراد" else "Undo import") {
                        backup(BackupAction.Undo)
                    }
                }
            }
            Group(ar, ar.tr("About Thakkir", "عن ذَكِّر")) {
                SettingRow(ar, "about", ar.tr("Privacy & licenses", "الخصوصية والتراخيص"), device.version) { about = true }
            }
        }
    }
}

@Composable
internal fun ReviewDialog(ar: Boolean, review: Review, action: (BackupAction) -> Unit) {
    val undo = review.source == Source.Undo
    val label = if (undo) {
        if (ar) "استعادة البيانات السابقة" else "Restore previous data"
    } else if (ar) "معاينة الاستيراد" else "Import preview"
    Dialog(onDismissRequest = { action(BackupAction.Cancel) }) {
        Column(Modifier.widthIn(max = 430.dp).background(Surface, RoundedCornerShape(24.dp))
            .verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
            BasicText(label, Modifier.testTag("review").semantics { heading() }, style = typeStyle(ar, 21, Ink, true))
            fun summary(snapshot: Snapshot): String {
                val settings = snapshot.preferences
                val count = (if (ar) AppLanguage.Arabic else AppLanguage.English).formatCount(snapshot.count)
                val text = if (settings.largeText) (if (ar) "نص كبير" else "Larger") else (if (ar) "عادي" else "Standard")
                val practice = settings.practice
                val city = if (ar) practice.place.arabic else practice.place.name
                val bookmarks = practice.entries.keys.count { it.startsWith("bookmark/") }
                val log = practice.entries.keys.count { it.endsWith("/done") }
                val summary = if (ar) "$city • علامات $bookmarks • صلوات $log" else
                    "$city • $bookmarks bookmarks • $log prayers"
                val tasks = practice.entries.keys.count { it.startsWith("task/") }
                val events = practice.entries.keys.count { it.startsWith("event/") }
                val planner = if (tasks + events == 0 && practice["plan"] == null) "" else
                    if (ar) "\nالمهام $tasks • المناسبات $events • صفحة الختمة ${practice.plan?.page ?: 0}"
                    else "\n$tasks tasks • $events events • Khatmah page ${practice.plan?.page ?: 0}"
                return "$count • ${settings.language.nativeName} • ${settings.theme.label(ar)} • $text\n$summary$planner"
            }
            listOf((if (ar) "الحالي" else "Current") to review.before,
                (if (ar) "بعد الاستعادة" else "After restore") to review.after).forEach { (name, item) ->
                Column {
                    BasicText(name, style = typeStyle(ar, 14, Muted))
                    BasicText(summary(item), style = typeStyle(ar, 16, Ink, true))
                }
            }
            if (review.after.legacy != null) BasicText(
                if (ar) "ستُحفظ بيانات الويب كاملة. سيُطبّق المظهر والعدّادات المتوافقة وعلامة القراءة."
                else "Web data is retained. Matching counters, theme and Quran bookmark are imported.",
                style = typeStyle(ar, 14, Muted))
            BasicText(if (undo) {
                if (ar) "سيُستبدل كل ما تغيّر منذ الاستيراد." else "Changes since the import will be replaced."
            } else if (ar) "ستُستبدل البيانات الحالية. يمكنك التراجع عن آخر استيراد فقط."
            else "This replaces current data. Only the latest import can be undone.", style = typeStyle(ar, 15, Ink))
            Pill(if (undo) (if (ar) "استعادة" else "Restore") else (if (ar) "استيراد" else "Import"),
                "applyBackup", true) { action(BackupAction.Apply) }
            Pill(if (ar) "إلغاء" else "Cancel", "cancelBackup", false) { action(BackupAction.Cancel) }
        }
    }
}
