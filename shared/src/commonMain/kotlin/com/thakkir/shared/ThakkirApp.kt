package com.thakkir.shared

import com.thakkir.shared.data.*
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ThakkirApp(
    language: AppLanguage,
    counter: SebhaCounter,
    languagesOpen: Boolean,
    showLanguages: (Boolean) -> Unit,
    destination: Destination = Destination.Sebha,
    navigate: (Destination) -> Unit = {},
    reminder: ReminderState = ReminderState(),
    onReminder: (ReminderAction) -> Unit = {},
    notificationsAllowed: Boolean = false,
    transfer: Transfer = Transfer.Idle,
    onBackup: (BackupAction) -> Unit = {},
    device: Device = Device(),
    onLanguageChange: (AppLanguage) -> Unit,
) {
    val state by counter.state.collectAsState()
    val saved = state as? CounterState.Ready
    Design(saved?.preferences ?: Preferences(), language) {
        if (languagesOpen) {
            LanguageScreen(language, onLanguageChange) { showLanguages(false) }
        } else {
            Column(Modifier.fillMaxSize().background(LocalPalette.current.card).navigationBarsPadding()) {
                Box(Modifier.weight(1f).fillMaxWidth().background(Surface)) {
                    when (destination) {
                        Destination.Sebha -> SebhaScreen(language, state, counter, counter::increment, counter::reset, counter::retry) {
                            showLanguages(true)
                        }
                        Destination.Prayers -> PrayerScreen(language, reminder, onReminder,
                            saved?.preferences?.practice ?: Practice(), counter, device, notificationsAllowed,
                            { navigate(Destination.Sebha) }, { showLanguages(true) })
                        Destination.Quran -> if (saved != null) QuranScreen(language.rtl, saved.preferences.practice, counter, device.library)
                        Destination.Adhkar -> if (saved != null) AdhkarScreen(language.rtl, saved.preferences.practice, counter, device.library)
                        Destination.More -> if (saved != null) MoreScreen(language.rtl, saved.preferences.practice,
                            saved.count, counter, device, notificationsAllowed) { onReminder(ReminderAction.Settings) }
                        Destination.Settings -> if (saved != null) {
                            SettingsScreen(language, saved, counter, { showLanguages(true) },
                                notificationsAllowed, { onReminder(ReminderAction.Settings) }, transfer, onBackup, device)
                        } else if (state == CounterState.StorageError) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Pill(language.sebha.retry, "retry", true, counter::retry)
                            }
                        }
                    }
                }
                Navigation(language.rtl, destination, navigate)
            }
        }
        if (transfer is Transfer.Preview) ReviewDialog(language.rtl, transfer.review, onBackup)
    }
}

@Composable
private fun LanguageScreen(language: AppLanguage, onLanguageChange: (AppLanguage) -> Unit, done: () -> Unit) {
    val rtl = language.rtl
    val strings = language.copy
    BoxWithConstraints(Modifier.fillMaxSize().background(Surface)) {
        val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        val banner = (maxHeight * 0.52f).coerceIn(320.dp, 505.dp) * scale
        val corner = 32.dp
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Box(Modifier.fillMaxWidth().height(banner)) {
                Skyline(Modifier.matchParentSize())
                HeaderButton(
                    label = if (rtl) "تم" else "Done",
                    modifier = Modifier.align(Alignment.TopEnd).safeDrawingPadding().padding(horizontal = 18.dp),
                    tag = "done",
                    onClick = done,
                )
                Column(
                    Modifier.align(Alignment.Center).offset(y = -banner * 0.087f)
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                        .padding(horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    BasicText(
                        strings.title,
                        style = TextStyle(
                            fontFamily = FontFamily.Serif,
                            fontSize = if (rtl) 66.sp else 52.sp,
                            fontWeight = FontWeight.Bold,
                            color = Paper,
                            textAlign = TextAlign.Center,
                        ),
                    )
                    Spacer(Modifier.height(4.dp))
                    BasicText(
                        strings.subtitle,
                        style = TextStyle(
                            fontSize = if (rtl) 20.sp else 16.sp,
                            textAlign = TextAlign.Center,
                            color = Color(0xFFF9E7C0),
                        ),
                    )
                }
                Box(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(corner)
                        .background(Surface, RoundedCornerShape(topStart = corner, topEnd = corner)),
                )
            }
            Column(
                Modifier.align(Alignment.CenterHorizontally)
                    .widthIn(max = 500.dp).fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                    .padding(horizontal = 26.dp).padding(top = 6.dp, bottom = 22.dp),
            ) {
                BasicText(
                    strings.heading, Modifier.semantics { heading() },
                    style = TextStyle(color = Ink, fontWeight = FontWeight.Bold, fontSize = 26.sp),
                )
                Spacer(Modifier.height(6.dp))
                BasicText(
                    strings.hint,
                    style = TextStyle(color = Muted, fontSize = if (rtl) 16.sp else 14.sp, lineHeight = 22.sp),
                )
                Column(
                    Modifier.fillMaxWidth().padding(top = 24.dp).selectableGroup(),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    AppLanguage.entries.forEach { option ->
                        LanguageOption(option, option == language) { onLanguageChange(option) }
                    }
                }
                Row(
                    Modifier.align(Alignment.CenterHorizontally).padding(top = 30.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PrivacyMark()
                    Spacer(Modifier.width(8.dp))
                    BasicText(strings.privacy, style = TextStyle(color = Muted, fontSize = if (rtl) 15.sp else 13.sp))
                }
            }
        }
    }
}

@Composable
private fun LanguageOption(option: AppLanguage, selected: Boolean, select: () -> Unit) {
    val outline = RoundedCornerShape(20.dp)
    Row(
        Modifier.fillMaxWidth().clip(outline)
            .background(if (selected) LocalPalette.current.wash else LocalPalette.current.card)
            .border(if (selected) 2.dp else 1.dp, if (selected) Teal else LocalPalette.current.line, outline)
            .selectable(selected, role = Role.RadioButton, onClick = select)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            Modifier.size(44.dp).clearAndSetSemantics {}
                .background(if (selected) Teal else Surface, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(
                option.glyph,
                style = TextStyle(
                    fontFamily = FontFamily.Serif, fontSize = 23.sp,
                    fontWeight = FontWeight.Bold, color = if (selected) Surface else Ink,
                ),
            )
        }
        BasicText(
            option.nativeName,
            Modifier.weight(1f).wrapContentWidth(Alignment.Start),
            style = TextStyle(color = Ink, fontSize = if (option.rtl) 22.sp else 18.sp, fontWeight = FontWeight.SemiBold),
        )
        if (selected) {
            val check = Teal
            val mark = Surface
            Canvas(Modifier.size(24.dp)) {
                drawCircle(check)
                val stroke = 2.dp.toPx()
                fun at(x: Float, y: Float) = Offset(size.width * x, size.height * y)
                drawLine(mark, at(.28f, .5f), at(.44f, .66f), stroke, StrokeCap.Round)
                drawLine(mark, at(.44f, .66f), at(.73f, .35f), stroke, StrokeCap.Round)
            }
        } else {
            Box(Modifier.size(24.dp).border(1.5.dp, Color(0xFF8AA098), CircleShape))
        }
    }
}

@Composable
private fun PrivacyMark() {
    val tint = Muted
    Canvas(Modifier.size(17.dp)) {
        val r = size.width / 16
        val shield = Path().apply {
            moveTo(8*r, r)
            lineTo(14*r, 3*r)
            cubicTo(14*r, 10*r, 13*r, 12*r, 8*r, 15*r)
            cubicTo(3*r, 12*r, 2*r, 10*r, 2*r, 3*r)
            close()
        }
        drawPath(shield, tint, style = Stroke(1.4f*r))
        drawLine(tint, Offset(5*r, 7.5f*r), Offset(7*r, 9.5f*r), 1.4f*r, StrokeCap.Round)
        drawLine(tint, Offset(7*r, 9.5f*r), Offset(11*r, 5.5f*r), 1.4f*r, StrokeCap.Round)
    }
}
