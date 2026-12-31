package com.thakkir.shared

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.thakkir.shared.data.CounterState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val Brass = Color(0xFFB58F4F)
private val Sand = Color(0xFFFFDB99)

@Composable
internal fun SebhaScreen(
    language: AppLanguage,
    state: CounterState,
    counter: com.thakkir.shared.data.SebhaCounter,
    increment: () -> Unit,
    reset: () -> Unit,
    retry: () -> Unit,
    languages: () -> Unit,
) {
    val words = language.sebha
    val saved = state as? CounterState.Ready
    val p = saved?.preferences?.practice ?: Practice()
    val id = p.selected
    val base = id == "3"
    val count = if (base) saved?.count ?: 0L else p.count("counter/$id")
    val title = if (base) "سُبْحَانَ اللَّهِ" else p["name/$id"] ?: beads[id.toInt() - 1].text
    val goal = p["goal/$id"]?.toInt() ?: if (id == "13") 1 else 100
    var choosing by remember { mutableStateOf(false) }
    if (choosing) ChooseBeads(language.rtl, p, counter, saved?.count ?: 0) { choosing = false }
    var confirming by remember { mutableStateOf(false) }
    BoxWithConstraints(Modifier.fillMaxSize().background(Surface)) {
        val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        val banner = (maxHeight * .35f).coerceIn(260.dp, 375.dp) * scale
        val diameter = minOf(maxWidth - 48.dp, (maxHeight * .375f).coerceIn(246.dp, 354.dp))
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.fillMaxWidth().height(banner)) {
                Skyline(Modifier.matchParentSize())
                Row(
                    Modifier.fillMaxWidth().safeDrawingPadding().padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    BasicText(language.copy.title, style = TextStyle(
                        fontSize = if (language.rtl) 27.sp else 21.sp,
                        fontFamily = FontFamily.Serif, color = Paper, fontWeight = FontWeight.Bold,
                    ))
                    HeaderButton(words.language, Modifier, "language", languages)
                }
                Column(
                    Modifier.align(Alignment.Center).offset(y = -banner * .079f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    BasicText(title, Modifier.padding(horizontal = 22.dp).clickable { choosing = true }, maxLines = 2,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, style = TextStyle(
                        textAlign = TextAlign.Center,
                        fontFamily = FontFamily.Serif, color = Paper, fontSize = if (title.length > 20) 22.sp else 36.sp,
                        fontWeight = FontWeight.Bold,
                    ))
                    if (base && !language.rtl) {
                        BasicText("SubhanAllah", style = TextStyle(
                            color = Sand, fontSize = 15.sp, letterSpacing = 1.sp,
                        ))
                    }
                }
                Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(28.dp)
                    .background(Surface, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)))
            }
            Column(
                Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(
                    WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
                )).padding(bottom = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Flourish()
                    BasicText(words.heading, Modifier.padding(horizontal = 14.dp).semantics { heading() },
                        style = TextStyle(fontWeight = FontWeight.SemiBold, color = Ink, fontSize = 23.sp))
                    Flourish()
                }
                if (saved != null) BasicText(language.rtl.tr("Choose dhikr", "اختر ذكرك") + "  ·  " +
                    language.formatCount(goal.toLong()) + (if (count >= goal) "  ✓" else "  ›"),
                    Modifier.testTag("chooseBeads").clickable { choosing = true }.padding(10.dp),
                    style = typeStyle(language.rtl, 16, Teal, true))
                when (state) {
                    CounterState.Loading -> Box(Modifier.size(diameter), contentAlignment = Alignment.Center) {
                        BasicText("…", style = TextStyle(color = Teal, fontSize = 36.sp))
                    }
                    CounterState.StorageError -> Column(
                        Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        BasicText(words.error, style = TextStyle(color = Ink, fontSize = 17.sp))
                        ActionButton(words.retry, "retry", onClick = retry)
                    }
                    is CounterState.Ready -> {
                        CounterDial(language, count, Modifier.size(diameter)) {
                            if (base) increment() else counter.practice { it.step("counter/$id") }
                        }
                        Spacer(Modifier.height(18.dp))
                        ActionButton(words.reset, "reset", enabled = count > 0) { confirming = true }
                        if (confirming) {
                            Dialog(onDismissRequest = { confirming = false }) {
                                Column(
                                    Modifier.widthIn(max = 356.dp).background(Surface, RoundedCornerShape(24.dp))
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    BasicText(words.confirm, style = TextStyle(
                                        fontSize = 20.sp, color = Ink, textAlign = TextAlign.Center,
                                        fontWeight = FontWeight.SemiBold,
                                    ))
                                    Spacer(Modifier.height(20.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        ActionButton(words.cancel, "cancel", Modifier.weight(1f)) { confirming = false }
                                        ActionButton(words.reset, "confirm", Modifier.weight(1f)) {
                                            confirming = false
                                            if (base) reset() else counter.practice { it.put("counter/$id", null) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CounterDial(language: AppLanguage, count: Long, modifier: Modifier, increment: () -> Unit) {
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val label = language.formatCount(count)
    val lit = litBeads(count)
    Box(
        modifier.clip(CircleShape).testTag("increment").semantics { stateDescription = label }.clickable(
            interactionSource = interactions, indication = null,
            role = Role.Button, onClickLabel = language.sebha.tap, onClick = increment,
        ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.matchParentSize()) {
            val radius = size.minDimension * .454f
            val bead = radius * .071f
            drawCircle(Color(0xFFD4C6A7), radius, style = Stroke(1.5.dp.toPx()))
            repeat(BEADS) { i ->
                val angle = 2 * PI * i / BEADS - PI / 2
                val spot = center + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * radius
                val colors = if (i < lit) {
                    listOf(Color(0xFFFFE5A3), Color(0xFFDAA34C), Color(0xFFA46B24))
                } else {
                    listOf(Color(0xFFFAF8ED), Color(0xFFDDD7C6), Color(0xFFC6BFAE))
                }
                drawCircle(Brush.radialGradient(colors, spot - Offset(bead*.32f, bead*.38f), bead*1.5f), bead, spot)
            }
        }
        Box(
            Modifier.fillMaxSize(.775f).scale(if (pressed) .963f else 1f)
                .background(Brush.linearGradient(listOf(Color(0xFF137766), Color(0xFF063F3B))), CircleShape)
                .padding(7.dp).border(1.dp, Sand.copy(alpha = .55f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            val fontScale = LocalDensity.current.fontScale
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val digitSize = minOf(82f, 275f / label.length, 72f / fontScale.coerceAtLeast(1f))
                BasicText(label, Modifier.testTag("count"), style = TextStyle(
                    fontSize = digitSize.sp, color = Paper, fontWeight = FontWeight.Medium,
                    lineHeight = (digitSize * 1.2f).sp, textAlign = TextAlign.Center,
                ))
                BasicText(language.sebha.tap, style = TextStyle(
                    fontSize = if (language.rtl) 17.sp else 15.sp,
                    color = Sand, textAlign = TextAlign.Center,
                ))
            }
        }
    }
}

@Composable
internal fun HeaderButton(label: String, modifier: Modifier, tag: String, onClick: () -> Unit) {
    Box(
        modifier.heightIn(min = 48.dp).testTag(tag).clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            label, Modifier.border(1.dp, Paper.copy(alpha = .42f), CircleShape)
                .background(Paper.copy(alpha = .08f), CircleShape).padding(horizontal = 16.dp, vertical = 7.dp),
            style = TextStyle(color = Paper, fontSize = 14.sp, fontWeight = FontWeight.Medium),
        )
    }
}

@Composable
private fun ActionButton(
    label: String, tag: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit,
) {
    val primary = tag == "confirm"
    val tint = if (primary) Surface else if (enabled) Teal else Color(0xFF75807A)
    Row(
        modifier.heightIn(min = 50.dp).testTag(tag).clip(CircleShape)
            .background(if (primary) Teal else Color.Transparent)
            .border(1.dp, if (primary || enabled) Teal else Color(0xFFC7CCC2), CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = if (tag == "reset") 28.dp else 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (tag == "reset") {
            Canvas(Modifier.size(19.dp)) {
                val r = size.width / 20f
                val width = 1.8f*r
                drawArc(tint, -140f, 285f, false, Offset(3*r, 3*r), Size(14*r, 14*r),
                    style = Stroke(width, cap = StrokeCap.Round))
                drawLine(tint, Offset(4*r,r), Offset(4*r,6*r), width, StrokeCap.Round)
                drawLine(tint, Offset(4*r,6*r), Offset(9*r,6*r), width, StrokeCap.Round)
            }
            Spacer(Modifier.width(9.dp))
        }
        BasicText(label, style = TextStyle(color = tint, fontSize = 16.sp, fontWeight = FontWeight.Medium))
    }
}

@Composable
private fun Flourish() {
    val background = Surface
    Canvas(Modifier.size(44.dp, 12.dp)) {
        val d = size.height * .27f
        drawLine(Brass, Offset(0f, center.y), Offset(size.width, center.y), 1.dp.toPx())
        drawCircle(background, d * 1.8f)
        drawRect(Brass, topLeft = center - Offset(d, d), size = Size(2*d, 2*d))
    }
}
