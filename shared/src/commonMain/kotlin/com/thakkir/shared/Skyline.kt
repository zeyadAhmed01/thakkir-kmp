package com.thakkir.shared

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private val Gold = Color(0xFFFFD894)
private val Deep = Color(0xFF0A3639)
private val Pine = Color(0xFF06292C)

// The sky fills the available width. The moon and architecture keep their proportions.
@Composable
internal fun Skyline(modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val unit = minOf(w / 400f, h / 440f)
        drawRect(Brush.verticalGradient(
            0f to Color(0xFF06272E), .44f to Color(0xFF125051),
            .63f to Color(0xFF4C8A80), .82f to Color(0xFFF4C687), 1f to Deep,
        ))
        val moon = Offset(w / 2f, h * .205f)
        drawCircle(Brush.radialGradient(
            listOf(Gold.copy(alpha = .19f), Gold.copy(alpha = 0f)), moon, 80f*unit,
        ), 80f*unit, moon)
        val stars = Random(17)
        repeat(94) {
            val x = stars.nextFloat()
            val y = stars.nextFloat() * .67f
            if (x in .15f.. .85f && y in .12f.. .57f) return@repeat
            drawCircle(Color.White.copy(alpha = stars.nextFloat() * .46f + .15f),
                (.35f + stars.nextFloat() * .62f) * unit, Offset(x*w, y*h))
        }
        fun star(x: Float, y: Float, r: Float) {
            val points = Path()
            repeat(8) { i ->
                val radius = if (i % 2 == 0) r else r * .26f
                val angle = PI * i / 4
                val px = x + cos(angle).toFloat() * radius
                val py = y + sin(angle).toFloat() * radius
                if (i == 0) points.moveTo(px, py) else points.lineTo(px, py)
            }
            points.close()
            drawPath(points, Gold)
        }
        star(.18f*w, .21f*h, 3.2f*unit)
        star(.84f*w, .255f*h, 4.2f*unit)
        star(.082f*w, .44f*h, 3.7f*unit)
        star(.925f*w, .12f*h, 2.5f*unit)
        withTransform({
            translate(moon.x, moon.y)
            scale(unit, unit, Offset.Zero)
        }) {
            drawPath(Path().apply {
                moveTo(4f, -20f)
                cubicTo(-23f, -22f, -26f, 17f, -1f, 20f)
                cubicTo(11f, 21f, 19f, 12f, 20f, 4f)
                cubicTo(5f, 19f, -15f, -5f, 4f, -20f)
            }, Gold)
            star(11f, -9f, 6f)
        }

        val base = h * .94f
        drawPath(Path().apply {
            moveTo(0f, .63f*h)
            cubicTo(.24f*w, .66f*h, .26f*w, .82f*h, .58f*w, .77f*h)
            lineTo(w, .64f*h)
            lineTo(w, h); lineTo(0f, h); close()
        }, Color(0xFF58877B))
        drawPath(Path().apply {
            moveTo(0f, .73f*h)
            cubicTo(.4f*w, .84f*h, .72f*w, .63f*h, w, .69f*h)
            lineTo(w, h); lineTo(0f, h); close()
        }, Color(0xFF386E66))

        val city = Random(5)
        var x = 0f
        while (x < w) {
            val width = (9 + city.nextInt(18)) * unit
            val top = (.786f + city.nextFloat() * .048f) * h
            val tone = if (city.nextBoolean()) Color(0xFF285959) else Color(0xFF2C605C)
            drawRect(tone, Offset(x, top), Size(width + unit, h - top))
            if (city.nextBoolean()) drawCircle(tone, width*.36f, Offset(x + width/2, top))
            if (city.nextBoolean()) drawRect(Gold, Offset(x + width/2, top + 6*unit), Size(2*unit, 3*unit))
            x += width
        }
        fun building(at: Float, zoom: Float, color: Color) {
            withTransform({
                translate(w * at, base)
                scale(unit * zoom, unit * zoom, Offset.Zero)
            }) { mosque(color) }
        }
        building(.19f, .59f, Color(0xFF1D5150))
        building(.735f, 1.06f, Deep)
        drawPath(Path().apply {
            moveTo(0f, .805f*h)
            cubicTo(.34f*w, .84f*h, .32f*w, .96f*h, .74f*w, .85f*h)
            lineTo(w, .82f*h)
            lineTo(w, h); lineTo(0f, h); close()
        }, Deep)
        listOf(.025f to 91, .078f to 71, .105f to 49, .163f to 53, .24f to 37,
            .895f to 48, .93f to 74, .977f to 93).forEach { (position, height) ->
            val cx = w * position
            val t = base - height * unit
            val d = height * unit * .16f
            drawPath(Path().apply {
                moveTo(cx, t)
                cubicTo(cx - d, t + 2*d, cx - d, base, cx, base)
                cubicTo(cx + d, base, cx + d, t + 2*d, cx, t)
            }, Pine)
        }
        drawPath(Path().apply {
            moveTo(0f, h*.86f)
            cubicTo(w*.3f, h*.875f, w*.6f, h*.98f, w, h*.84f)
            lineTo(w,h); lineTo(0f,h); close()
        }, Pine)
    }
}

private fun DrawScope.mosque(tone: Color) {
    fun block(x: Float, y: Float, width: Float, height: Float, color: Color = tone) =
        drawRect(color, Offset(x, y), Size(width, height))

    fun minaret(x: Float, height: Float) {
        val top = -height
        block(x - 4f, top + 26f, 8f, height - 26f)
        block(x - 6f, top + 40f, 12f, 3f)
        block(x - 5f, top + 24f, 10f, 3f)
        block(x - 2.8f, top + 14f, 5.6f, 12f)
        drawPath(Path().apply {
            moveTo(x, top); lineTo(x - 4f, top + 15f); lineTo(x + 4f, top + 15f); close()
        }, tone)
        drawCircle(Gold, 1.25f, Offset(x, top))
        block(x - 1f, top + 18f, 2f, 5f, Gold)
        block(x - 2f, top + 30f, 1f, 6f, Gold)
        block(x + 1f, top + 30f, 1f, 6f, Gold)
    }
    minaret(-45f, 105f)
    minaret(45f, 139f)
    block(-57f, -46f, 114f, 50f)
    block(-33f, -59f, 66f, 15f)
    drawPath(Path().apply {
        moveTo(-30f, -59f)
        cubicTo(-33f, -80f, -11f, -80f, 0f, -92f)
        cubicTo(11f, -80f, 33f, -80f, 30f, -59f)
        close()
    }, tone)
    block(-.8f, -100f, 1.6f, 12f)
    drawCircle(Gold, 1.8f, Offset(0f, -100f))
    drawArc(Gold, 0f, 245f, false, Offset(-3.5f,-108f), Size(7f,7f), style = Stroke(1.4f))
    for (i in -3..3) {
        val x = i * 8f
        drawCircle(Gold, 1.45f, Offset(x, -54f))
        block(x-1.45f, -54f, 2.9f, 4.5f, Gold)
    }
    for (i in -4..4) {
        val x = i * 11f
        drawPath(Path().apply {
            moveTo(x-2.7f,-31f); lineTo(x-2.7f,-38f)
            quadraticTo(x-2.7f,-41f,x,-42f)
            quadraticTo(x+2.7f,-41f,x+2.7f,-38f)
            lineTo(x+2.7f,-31f); close()
        }, Gold.copy(alpha = .86f))
    }
}
