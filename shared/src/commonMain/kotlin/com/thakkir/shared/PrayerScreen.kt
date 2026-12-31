package com.thakkir.shared

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.time.Clock

internal fun String.digits(ar: Boolean) = if (!ar) this else buildString {
    for (c in this@digits) append(if (c in '0'..'9') '٠' + (c - '0') else c)
}

@Composable
internal fun Pill(label: String, tag: String, filled: Boolean, click: () -> Unit) {
    val ar = LocalLayoutDirection.current == LayoutDirection.Rtl
    val spoken = when (label) {
        "+" -> ar.tr("Increase text size", "تكبير الخط")
        "−" -> ar.tr("Decrease text size", "تصغير الخط")
        "+ 1" -> ar.tr("Add one", "أضف واحدًا")
        "− 1" -> ar.tr("Subtract one", "اطرح واحدًا")
        else -> null
    }
    Box(
        Modifier.testTag(tag).semantics { if (spoken != null) contentDescription = spoken }
            .sizeIn(minWidth = 48.dp, minHeight = 50.dp).clip(CircleShape)
            .background(if (filled) Teal else Color.Transparent)
            .border(1.dp, Teal, CircleShape)
            .clickable(role = Role.Button, onClick = click)
            .padding(horizontal = 17.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(label, style = TextStyle(
            fontSize = 16.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
            color = if (filled) Surface else Teal,
        ))
    }
}

private enum class Section { Location, History, Compass, Reminders }

@Composable
internal fun PrayerScreen(
    language: AppLanguage,
    reminder: ReminderState,
    action: (ReminderAction) -> Unit,
    practice: Practice, counter: com.thakkir.shared.data.SebhaCounter, device: Device, allowed: Boolean,
    back: () -> Unit,
    languages: () -> Unit,
) {
    val ar = language.rtl
    val now by produceState(Clock.System.now()) {
        while (true) {
            value = Clock.System.now()
            delay(60000L - value.toEpochMilliseconds() % 60000L)
        }
    }
    var panel by remember { mutableStateOf<Section?>(null) }
    val place = practice.place
    val day = remember(now, place) { runCatching { prayerDay(now, place) }.getOrNull() }
    val close = { panel = null }
    when (panel) {
        Section.Location -> LocationPanel(ar, place, counter, close)
        Section.History -> Journal(ar, practice, counter, close)
        Section.Compass -> QiblaPanel(ar, place, device, close)
        Section.Reminders -> AlertPanel(ar, device, allowed, { action(ReminderAction.Settings) }, place, now, close)
        null -> Unit
    }
    if (day == null) {
        Page(ar.tr("Prayer times unavailable", "تعذّر حساب المواقيت"), ar) {
            Choice(ar, ar.tr("Check location and time zone", "تحقق من الموقع والتوقيت"), "place") { panel = Section.Location }
        }
        return
    }
    val upcoming = day.upcoming(now).first()
    val tomorrow = upcoming.local.date != day.today
    val banner = 215.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
    val date = day.today.toString().split("-").reversed().joinToString(" / ").digits(ar)
    Column(
        Modifier.fillMaxSize().background(Surface).verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().height(banner)) {
            Skyline(Modifier.matchParentSize())
            Row(
                Modifier.fillMaxWidth().safeDrawingPadding().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                HeaderButton(language.sebha.heading, Modifier, "backSebha", back)
                HeaderButton(language.sebha.language, Modifier, "language", languages)
            }
            Column(Modifier.align(Alignment.Center).offset(y = -12.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                BasicText(ar.tr(place.name, place.arabic), Modifier.testTag("city").clickable { panel = Section.Location }, style = TextStyle(
                    fontFamily = FontFamily.Serif, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Paper,
                ))
                BasicText(date, style = TextStyle(
                    fontSize = 15.sp, color = Color(0xFFFFDF9C), textDirection = TextDirection.Ltr,
                ))
            }
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(22.dp)
                .background(Surface, RoundedCornerShape(topStart = 25.dp, topEnd = 25.dp)))
        }
        Column(Modifier.widthIn(max = 520.dp).fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
            .padding(horizontal = 18.dp).padding(bottom = 20.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                BasicText(if (ar) "مواقيت الصلاة" else "Prayer times", style = TextStyle(
                    color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                ))
                BasicText(place.zoneId, style = TextStyle(color = Muted, fontSize = 14.sp))
            }
            Spacer(Modifier.height(10.dp))
            Options {
                Pill(ar.tr("Location", "الموقع"), "place", false) { panel = Section.Location }
                Pill(ar.tr("Qibla", "القبلة"), "qibla", false) { panel = Section.Compass }
                Pill(ar.tr("Alerts", "التنبيهات"), "alerts", false) { panel = Section.Reminders }
            }
            Spacer(Modifier.height(10.dp))
            val rows = if (tomorrow) day.times + upcoming else day.times
            rows.forEach { entry ->
                val next = entry == upcoming
                val text = if (next) Surface else Ink
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 46.dp)
                        .background(if (next) Teal else Color.Transparent, RoundedCornerShape(15.dp))
                        .padding(horizontal = 15.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(if (next) 10.dp else 7.dp)
                        .background(if (next) Color(0xFFFFD686) else Color(0xFFC3B18B), CircleShape))
                    Spacer(Modifier.width(12.dp))
                    BasicText(if (ar) entry.prayer.arabic else entry.prayer.english, style = TextStyle(
                        fontSize = 17.sp, color = text, fontWeight = FontWeight.Medium,
                    ))
                    if (next) {
                        Spacer(Modifier.width(12.dp))
                        val label = if (tomorrow) {
                            if (ar) "غدًا" else "Tomorrow"
                        } else if (ar) "التالية" else "Next"
                        BasicText(label, Modifier.testTag("nextPrayer"), style = TextStyle(
                            color = Surface, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                        ))
                    }
                    Spacer(Modifier.weight(1f))
                    BasicText(entry.time.digits(ar), style = TextStyle(
                        fontSize = 18.sp, color = text, fontWeight = FontWeight.SemiBold,
                        textDirection = TextDirection.Ltr,
                    ))
                }
            }
            val completed = Prayer.entries.count { practice["${day.operationalDate}/$it/done"] != null }
            Choice(ar, ar.tr("Prayer log", "سجل الصلاة") + "   " + "$completed / 5".digits(ar), "log",
                ar.tr("History and daily worship", "التاريخ والعبادات اليومية") + " · " + day.operationalDate.toString().digits(ar)) {
                panel = Section.History
            }
            BasicText(
                methodName(ar, place.method) + " · " + ar.tr("Check against your local mosque", "راجع مواقيت مسجدك المحلي"),
                Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
                style = TextStyle(color = Muted, fontSize = 14.sp),
            )
            Spacer(Modifier.height(5.dp))
            TestPanel(ar, reminder, action)
        }
    }
}

@Composable
private fun TestPanel(ar: Boolean, reminder: ReminderState, action: (ReminderAction) -> Unit) {
    val pending = reminder.status == ReminderStatus.Pending
    val muted = reminder.status == ReminderStatus.Muted
    val blocked = reminder.status == ReminderStatus.Blocked
    val detail = when (reminder.status) {
        ReminderStatus.Idle -> if (ar) "إشعار صامت لمرة واحدة بعد إذنك." else "One silent notification with your permission."
        ReminderStatus.Pending -> if (ar) "تمت الجدولة. الكتم يلغي الإشعار." else "Scheduled. Mute to cancel."
        ReminderStatus.Muted -> if (ar) "تم كتم الاختبار." else "Test muted."
        ReminderStatus.Blocked -> if (ar) "الإشعارات غير مفعّلة. لم تتم الجدولة." else "Notifications are off. Nothing scheduled."
        ReminderStatus.Sent -> if (ar) "تم إرسال الإشعار التجريبي." else "Test notification sent."
        ReminderStatus.Failed -> if (ar) "تعذّر إرسال الإشعار. حاول مجددًا." else "Test unavailable. Please try again."
    }
    Column(Modifier.fillMaxWidth().background(LocalPalette.current.wash, RoundedCornerShape(22.dp)).padding(16.dp)) {
        BasicText(if (ar) "إشعار تجريبي" else "Test reminder",
            style = TextStyle(color = Ink, fontWeight = FontWeight.Bold, fontSize = 19.sp))
        BasicText(detail, Modifier.testTag("reminderStatus").padding(vertical = 6.dp),
            style = TextStyle(color = Muted, fontSize = 14.sp))
        if (!muted) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (seconds in listOf(10, 60)) {
                    val chosen = seconds == reminder.seconds
                    val label = if (seconds == 10) {
                        if (ar) "١٠ ثوانٍ" else "10 sec"
                    } else if (ar) "دقيقة" else "1 min"
                    Box(
                        Modifier.testTag("delay$seconds").heightIn(min = 48.dp)
                            .clip(CircleShape).selectable(chosen, role = Role.RadioButton) {
                                action(if (seconds == 10) ReminderAction.ShortDelay else ReminderAction.LongDelay)
                            }.padding(horizontal = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText((if (chosen) "●  " else "○  ") + label,
                            style = TextStyle(color = if (chosen) Teal else Muted, fontWeight = FontWeight.Medium, fontSize = 16.sp))
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!muted && !pending) {
                Pill(if (ar) "إرسال اختبار" else "Send test", "send", true) { action(ReminderAction.Send) }
            }
            if (blocked) {
                Pill(if (ar) "الإعدادات" else "Settings", "settings", false) { action(ReminderAction.Settings) }
            } else if (muted) {
                Pill(if (ar) "إلغاء الكتم" else "Unmute", "unmute", true) { action(ReminderAction.Unmute) }
            } else {
                Pill(if (ar) "كتم" else "Mute", "mute", false) { action(ReminderAction.Mute) }
            }
        }
    }
}
