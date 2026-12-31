package com.thakkir.shared

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.compose.ui.unit.Density
import com.thakkir.shared.data.Preferences
import com.thakkir.shared.data.Theme
import kotlin.math.*

internal val Paper = Color(0xFFFCF9F1)
internal data class Palette(
    val surface: Color, val card: Color, val wash: Color,
    val ink: Color, val muted: Color, val accent: Color, val line: Color,
)
private val light = Palette(Paper, Color.White, Color(0xFFE5F1E8), Color(0xFF143A37),
    Color(0xFF536D66), Color(0xFF086659), Color(0xFFD4DFD7))
private val dark = Palette(Color(0xFF0D201F), Color(0xFF142D2B), Color(0xFF1C3C37),
    Color(0xFFF6F1DD), Color(0xFFBAD0C6), Color(0xFF8AD9BB), Color(0xFF365650))
internal val LocalPalette = staticCompositionLocalOf { light }
internal val Surface @Composable get() = LocalPalette.current.surface
internal val Ink @Composable get() = LocalPalette.current.ink
internal val Muted @Composable get() = LocalPalette.current.muted
internal val Teal @Composable get() = LocalPalette.current.accent

@Composable
internal fun Design(settings: Preferences, language: AppLanguage, content: @Composable () -> Unit) {
    val night = when (settings.theme) {
        Theme.System -> isSystemInDarkTheme()
        Theme.Dark -> true
        Theme.Light -> false
    }
    val density = LocalDensity.current
    val scale = if (settings.largeText) 1.15f else 1f
    CompositionLocalProvider(
        LocalPalette provides if (night) dark else light,
        LocalDensity provides Density(density.density, density.fontScale * scale),
        LocalLayoutDirection provides if (language.rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
        content = content,
    )
}

// Use platform Arabic shaping and give diacritics room above and below each line.
@Composable
internal fun typeStyle(ar: Boolean, size: Int, color: Color = Ink, bold: Boolean = false) = TextStyle(
    fontSize = size.sp,
    lineHeight = (size * if (ar) 1.55f else 1.32f).sp,
    fontFamily = FontFamily.SansSerif,
    fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
    color = color,
)

enum class Destination(val tag: String, val en: String, val ar: String) {
    Sebha("navSebha", "Sebha", "المسبحة"),
    Prayers("prayers", "Prayers", "الصلاة"),
    Quran("quran", "Quran", "القرآن"),
    Adhkar("adhkar", "Adhkar", "الأذكار"),
    More("more", "More", "المزيد"),
    Settings("settingsTab", "Settings", "الضبط"),
}

@Composable
internal fun Navigation(ar: Boolean, current: Destination, go: (Destination) -> Unit) {
    val palette = LocalPalette.current
    Column(Modifier.background(palette.card)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(palette.line))
        Row(
            Modifier.fillMaxWidth().selectableGroup()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .padding(horizontal = 8.dp, vertical = 5.dp),
        ) {
            Destination.entries.forEach { screen ->
                val selected = screen == current
                val color = if (selected) Teal else Muted
                Column(
                    Modifier.weight(1f).testTag(screen.tag)
                        .selectable(selected, role = Role.Tab) { go(screen) }
                        .heightIn(min = 62.dp).padding(vertical = 3.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(Modifier.size(58.dp, 30.dp)
                        .background(if (selected) palette.wash else Color.Transparent, CircleShape),
                        contentAlignment = Alignment.Center) {
                        Canvas(Modifier.size(23.dp)) {
                            val r = size.width / 24
                            val stroke = Stroke(1.8f * r)
                            fun radial(i: Int, n: Int, radius: Float): Offset {
                                val angle = i * 2 * PI / n
                                return center + Offset(sin(angle).toFloat(), -cos(angle).toFloat()) * (radius * r)
                            }
                            when (screen) {
                                Destination.Sebha -> {
                                    repeat(11) { drawCircle(color, 1.85f*r, radial(it, 11, 8f)) }
                                    drawCircle(color, 3.2f*r)
                                }
                                Destination.Prayers -> {
                                    drawCircle(color, 9.5f*r, style = stroke)
                                    drawLine(color, center, radial(0, 12, 5.7f), stroke.width, StrokeCap.Round)
                                    drawLine(color, center, radial(4, 12, 4.5f), stroke.width, StrokeCap.Round)
                                }
                                Destination.Quran -> {
                                    for (side in listOf(-1, 1)) {
                                        val edge = center.x + side * 9*r
                                        drawLine(color, Offset(edge, 4*r), Offset(edge, 18*r), stroke.width)
                                        for (y in listOf(4, 18)) drawLine(color, Offset(edge, y*r),
                                            Offset(center.x, (y+3)*r), stroke.width)
                                    }
                                    drawLine(color, Offset(12*r, 7*r), Offset(12*r, 21*r), stroke.width)
                                }
                                Destination.Adhkar -> {
                                    repeat(8) { drawCircle(color, 3.5f*r, radial(it, 8, 6f), style = Stroke(1.3f*r)) }
                                    drawCircle(color, 2*r)
                                }
                                Destination.More -> {
                                    for (x in listOf(-1, 1)) for (y in listOf(-1, 1)) {
                                        drawCircle(color, 3.3f*r, center + Offset(x*5*r, y*5*r), style = stroke)
                                    }
                                }
                                Destination.Settings -> {
                                    drawCircle(color, 7.7f*r, style = stroke)
                                    drawCircle(color, 3f*r, style = stroke)
                                    repeat(8) { drawLine(color, radial(it, 8, 8f), radial(it, 8, 10f), 3*r, StrokeCap.Round) }
                                }
                            }
                        }
                    }
                    BasicText(if (ar) screen.ar else screen.en,
                        style = typeStyle(ar, 12, color, selected).copy(textAlign = TextAlign.Center))
                }
            }
        }
    }
}
