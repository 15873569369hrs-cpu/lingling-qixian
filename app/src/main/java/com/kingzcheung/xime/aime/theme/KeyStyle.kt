package com.kingzcheung.xime.aime.theme

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** 七种按键样式（spec §8.3）。 */
enum class KeyStyle(val cornerRadius: Dp) {
    PETAL(18.dp), OUTLINE(10.dp), CATPAW(999.dp), LACE(6.dp), GOLDEDGE(2.dp), BADGE(14.dp), GLITCH(8.dp);

    companion object {
        fun of(s: String?): KeyStyle = entries.firstOrNull { it.name.equals(s, ignoreCase = true) } ?: OUTLINE
    }
}

private val GOLD = Color(0xFFD4AF37)

/**
 * 在按键背景之上画样式装饰（矢量绘制，不用位图）。应放在 clip 之后，装饰被裁在键帽内。
 * [accent] 为当前人格主色；混合模式下 [style] 由调用方按列取 [ComboSkin.styleForColumn]。
 */
@Composable
fun Modifier.keyStyleDecoration(
    style: KeyStyle?,
    pressed: Boolean,
    accent: Color,
    isFunctionKey: Boolean = false,
    isSpace: Boolean = false,
    isEnter: Boolean = false,
): Modifier {
    if (style == null) return this
    val glitch by animateFloatAsState(if (pressed && style == KeyStyle.GLITCH) 1f else 0f, tween(80), label = "glitch")
    val scaled = if (style == KeyStyle.BADGE && pressed) graphicsLayer { scaleX = 0.96f; scaleY = 0.96f } else this
    return scaled.drawWithContent {
        drawContent()
        val r = style.cornerRadius.toPx().coerceAtMost(size.minDimension / 2)
        when (style) {
            KeyStyle.PETAL -> if (pressed) daisy(center, size.minDimension * 0.22f, accent)
            KeyStyle.OUTLINE -> drawRoundRect(accent, cornerRadius = CornerRadius(r), style = Stroke(1.5.dp.toPx()),
                topLeft = Offset(0.75.dp.toPx(), 0.75.dp.toPx()), size = Size(size.width - 1.5.dp.toPx(), size.height - 1.5.dp.toPx()))
            KeyStyle.CATPAW -> {
                if (isSpace) catEars(accent)
                if (pressed) pawPad(accent)
            }
            KeyStyle.LACE -> laceEdge(accent)
            KeyStyle.GOLDEDGE -> {
                drawRoundRect(GOLD, cornerRadius = CornerRadius(r), style = Stroke(0.75.dp.toPx()))
                if (pressed) drawRect(Brush.radialGradient(listOf(GOLD.copy(alpha = 0.35f), Color.Transparent), center, size.maxDimension / 1.6f))
            }
            KeyStyle.BADGE -> {
                if (isEnter) badge(accent)
                if (isSpace) bun(accent)
            }
            KeyStyle.GLITCH -> if (glitch > 0f) {
                val dx = 2.dp.toPx() * glitch
                drawRoundRect(Color(0x99FF2D55), Offset(-dx, 0f), size, CornerRadius(r), Stroke(1.dp.toPx()))
                drawRoundRect(Color(0x9900E5FF), Offset(dx, 0f), size, CornerRadius(r), Stroke(1.dp.toPx()))
            }
        }
        if (isFunctionKey && style != KeyStyle.OUTLINE && style != KeyStyle.GOLDEDGE) {
            drawRoundRect(accent.copy(alpha = 0.35f), cornerRadius = CornerRadius(r), style = Stroke(1.dp.toPx()))
        }
    }
}

private fun DrawScope.daisy(c: Offset, radius: Float, accent: Color) {
    val petal = radius * 0.42f
    for (i in 0 until 8) {
        val a = 2 * PI * i / 8
        drawCircle(Color.White.copy(alpha = 0.85f), petal, Offset(c.x + cos(a).toFloat() * radius * 0.6f, c.y + sin(a).toFloat() * radius * 0.6f))
    }
    drawCircle(accent, petal * 0.9f, c)
}

private fun DrawScope.catEars(accent: Color) {
    val w = size.width; val h = size.height * 0.28f; val ear = size.height * 0.32f
    for (x in listOf(w * 0.22f, w * 0.78f)) {
        val p = Path().apply { moveTo(x - ear / 2, h); lineTo(x, 0f); lineTo(x + ear / 2, h); close() }
        drawPath(p, accent.copy(alpha = 0.55f))
    }
}

private fun DrawScope.pawPad(accent: Color) {
    val c = center; val s = size.minDimension * 0.16f
    drawCircle(accent.copy(alpha = 0.45f), s, Offset(c.x, c.y + s * 0.6f))
    for (dx in listOf(-1.2f, 0f, 1.2f)) drawCircle(accent.copy(alpha = 0.45f), s * 0.42f, Offset(c.x + dx * s, c.y - s * 0.75f))
}

private fun DrawScope.laceEdge(accent: Color) {
    val r = 3.dp.toPx(); var x = r
    while (x < size.width) { drawCircle(accent.copy(alpha = 0.5f), r, Offset(x, size.height)); x += r * 2.2f }
}

private fun DrawScope.badge(accent: Color) {
    val w = size.width * 0.28f; val h = size.height * 0.2f
    drawLine(accent, Offset(size.width / 2, 0f), Offset(size.width / 2, h * 0.6f), 1.dp.toPx())
    drawRoundRect(accent.copy(alpha = 0.7f), Offset(size.width / 2 - w / 2, h * 0.6f), Size(w, h), CornerRadius(2.dp.toPx()))
}

private fun DrawScope.bun(accent: Color) {
    val r = size.height * 0.16f; val c = Offset(size.width - r * 2f, size.height / 2)
    drawCircle(Color.White.copy(alpha = 0.9f), r, c)
    drawCircle(accent, r, c, style = Stroke(1.dp.toPx()))
    drawCircle(accent, r * 0.12f, Offset(c.x - r * 0.35f, c.y - r * 0.1f))
    drawCircle(accent, r * 0.12f, Offset(c.x + r * 0.35f, c.y - r * 0.1f))
}
