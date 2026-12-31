package com.thakkir.shared

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable
internal fun About(ar: Boolean, device: Device, close: () -> Unit) {
    val notices = listOf(
        "sources" to ar.tr("Sources & credits", "المصادر ونِسَب الأعمال"),
        "tanzil" to ar.tr("Quran · Tanzil", "القرآن الكريم · تنزيل"),
        "hadith-api" to ar.tr("Hadith API · Unlicense", "الأحاديث · Unlicense"),
        "thakkir" to ar.tr("Thakkir · MIT", "ذَكِّر · MIT"),
        "adhan-kotlin" to "Adhan Kotlin · MIT",
        "modules" to ar.tr("Software components", "مكتبات البرمجيات"),
        "Apache-2.0" to "Apache License 2.0",
    )
    var name by rememberSaveable { mutableStateOf<String?>(null) }
    val notice = notices.find { it.first == name }
    val position = rememberScrollState()
    val title = ar.tr("Privacy & licenses", "الخصوصية والتراخيص")
    fun back() { if (name != null) name = null else close() }
    Dialog(::back, DialogProperties(usePlatformDefaultWidth = false)) {
        Page(notice?.second ?: title, ar, ::back) {
            if (notice == null) {
                Column(Modifier.fillMaxSize().verticalScroll(position).padding(vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Panel {
                        Heading(ar, ar.tr("Local test build", "نسخة اختبار محلية"))
                        Note(ar, device.version)
                        Note(ar, ar.tr(
                            "Your counts, saved places and plans stay on this device. No account, location tracking or analytics.",
                            "تبقى أعدادك وأماكنك المحفوظة وخططك على هذا الجهاز. لا حسابات ولا تتبّع للموقع ولا تحليلات."))
                        Note(ar, ar.tr(
                            "Exported backups are unencrypted. Choose a private folder. Copying or sharing sends text to the clipboard or the app you choose.",
                            "النسخ المصدّرة غير مشفّرة. اختر مجلدًا خاصًا. يرسل النسخ أو المشاركة النص إلى الحافظة أو التطبيق الذي تختاره."))
                        Note(ar, ar.tr(
                            "Check local prayer times and Hijri dates. Android may delay reminders.",
                            "تحقق من أوقات الصلاة والتواريخ الهجرية محليًا. قد يؤخّر أندرويد التذكيرات."))
                    }
                    notices.forEach { (key, title) -> Choice(ar, title, "license-$key") { name = key } }
                }
            } else key(notice.first) {
                var text by remember { mutableStateOf(ar.tr("Loading…", "جارٍ التحميل…")) }
                LaunchedEffect(notice.first) {
                    text = device.notice(notice.first) ?: ar.tr("Notice unavailable", "تعذّر تحميل الترخيص")
                }
                BasicText(text, Modifier.testTag("notice").fillMaxSize().verticalScroll(rememberScrollState())
                    .padding(vertical = 14.dp), style = typeStyle(false, 15, Ink).copy(textDirection = TextDirection.Ltr))
            }
        }
    }
}
