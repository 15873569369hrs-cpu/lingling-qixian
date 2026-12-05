package com.kingzcheung.xime.aime.theme

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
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
 *
 * 立绘皮肤（[AimeSkinState.art]）：每个键先画一层液态玻璃（顶部高光、亮边、彩虹色散边，按尺寸缓存，不按不重画），
 * 人格装饰只留在空格/回车/功能键上（用户：大部分透明玻璃，少部分个性化）；光效开着时按下有彩虹光晕。
 */
@Composable
fun Modifier.keyStyleDecoration(
    style: KeyStyle?,
    pressed: Boolean,
    accent: Color,
    isFunctionKey: Boolean = false,
    isSpace: Boolean = false,
    isEnter: Boolean = false,
    label: String = "",
): Modifier {
    if (style == null) return this
    val art = AimeSkinState.art.value
    val fx = AimeSkinState.effects.value
    val glitch by animateFloatAsState(if (pressed && style == KeyStyle.GLITCH) 1f else 0f, tween(80), label = "glitch")
    val glow by animateFloatAsState(if (pressed && art && fx) 1f else 0f, tween(if (pressed) 60 else 320), label = "glow")
    val signatureKey = isSpace || isEnter || isFunctionKey
    // 立绘皮肤下普通键不画人格常驻装饰（描边、蕾丝、金边），只保留按下效果。
    val persona = !art || signatureKey
    val scaled = if (style == KeyStyle.BADGE && pressed) graphicsLayer { scaleX = 0.96f; scaleY = 0.96f } else this
    return scaled.drawWithCache {
        if (size.width <= 0f || size.height <= 0f) {
            // 首帧或隐藏态未获得有效尺寸时跳过装饰绘制，防止步长为 0 引发死循环
            return@drawWithCache onDrawWithContent { drawContent() }
        }
        val r = style.cornerRadius.toPx().coerceAtMost(size.minDimension / 2)
        val glass = if (art) GlassBrushes(size, r, Offset(size.width / 2, size.height / 2)) else null
        onDrawWithContent {
            drawContent()
            glass?.draw(this, glow)
            // 立绘皮肤：功能键是特色键（人格色玻璃 + 角上星光），普通键只有少量差异（淡染 / 小星光）。
            if (art && signatureKey) {
                drawRoundRect(Brush.verticalGradient(listOf(accent.copy(alpha = 0.34f), accent.copy(alpha = 0.14f))), cornerRadius = CornerRadius(r))
                if (!isSpace && !isEnter) sparkle(Offset(size.width - 7.dp.toPx(), 7.dp.toPx()), 3.5.dp.toPx(), accent)
            } else if (art && !signatureKey) when (glassVariant(label)) {
                GlassVariant.TINT -> drawRoundRect(accent.copy(alpha = 0.14f), cornerRadius = CornerRadius(r))
                GlassVariant.SPARKLE -> sparkle(Offset(size.width - 6.dp.toPx(), 6.dp.toPx()), 2.5.dp.toPx(), Color.White)
                GlassVariant.PLAIN -> Unit
            }
            when (style) {
                KeyStyle.PETAL -> {
                    if (pressed) daisy(center, size.minDimension * 0.22f, accent)
                    if (art && isSpace) { daisy(Offset(size.height * 0.6f, center.y), size.height * 0.16f, accent); daisy(Offset(size.width - size.height * 0.6f, center.y), size.height * 0.16f, accent) }
                    if (art && isEnter) daisy(Offset(size.width - size.height * 0.32f, size.height * 0.3f), size.height * 0.14f, accent)
                }
                KeyStyle.OUTLINE -> {
                    if (persona) drawRoundRect(accent, cornerRadius = CornerRadius(r), style = Stroke(1.5.dp.toPx()),
                        topLeft = Offset(0.75.dp.toPx(), 0.75.dp.toPx()), size = Size(size.width - 1.5.dp.toPx(), size.height - 1.5.dp.toPx()))
                    if (art && (isSpace || isEnter)) shield(accent)
                }
                KeyStyle.CATPAW -> {
                    if (isSpace || (art && isEnter)) catEars(accent)
                    if (pressed) pawPad(accent)
                }
                KeyStyle.LACE -> if (persona) {
                    laceEdge(accent)
                    if (art && (isSpace || isEnter)) waves(accent)
                }
                KeyStyle.GOLDEDGE -> {
                    if (persona) drawRoundRect(GOLD, cornerRadius = CornerRadius(r), style = Stroke(if (art) 1.2.dp.toPx() else 0.75.dp.toPx()))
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
                drawRoundRect(accent.copy(alpha = if (art) 0.55f else 0.35f), cornerRadius = CornerRadius(r), style = Stroke(1.dp.toPx()))
            }
        }
    }
}

/** 一个键的液态玻璃笔刷，按尺寸缓存（drawWithCache 里建，尺寸不变不重建）。 */
private class GlassBrushes(size: Size, private val r: Float, center: Offset) {
    private val specular = Brush.verticalGradient(0f to Color.White.copy(alpha = 0.55f), 1f to Color.Transparent, startY = 0f, endY = size.height * 0.55f)
    private val rim = Brush.linearGradient(listOf(Color.White.copy(alpha = 0.95f), Color.White.copy(alpha = 0.18f)), Offset.Zero, Offset(size.width, size.height))
    private val dispersion = Brush.sweepGradient(AimeFx.DISPERSION, center)
    private val topSize = Size(size.width, size.height * 0.55f)

    fun draw(scope: DrawScope, glow: Float) = with(scope) {
        val cr = CornerRadius(r)
        drawRoundRect(specular, size = topSize, cornerRadius = cr)
        val w = 1.dp.toPx()
        drawRoundRect(rim, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), cr, style = Stroke(w))
        val d = 1.3.dp.toPx(); val inset = w + d / 2
        drawRoundRect(dispersion, Offset(inset, inset), Size(size.width - 2 * inset, size.height - 2 * inset),
            CornerRadius((r - inset).coerceAtLeast(0f)), alpha = 0.45f + 0.55f * glow, style = Stroke(d + 1.5.dp.toPx() * glow))
        if (glow > 0f) drawRoundRect(Color.White.copy(alpha = 0.22f * glow), cornerRadius = cr)
    }
}

/** 四角星光：特色键用人格色，普通键用白色小一号。 */
private fun DrawScope.sparkle(c: Offset, r: Float, color: Color) {
    val k = r * 0.28f
    val p = Path().apply {
        moveTo(c.x, c.y - r); quadraticTo(c.x + k, c.y - k, c.x + r, c.y); quadraticTo(c.x + k, c.y + k, c.x, c.y + r)
        quadraticTo(c.x - k, c.y + k, c.x - r, c.y); quadraticTo(c.x - k, c.y - k, c.x, c.y - r); close()
    }
    drawPath(p, color.copy(alpha = 0.9f))
}

private fun DrawScope.shield(accent: Color) {
    val h = size.height * 0.46f; val w = h * 0.82f
    val x = if (size.width > size.height * 2.5f) size.width - w * 1.6f else size.width - w * 1.25f
    val y = (size.height - h) / 2
    val p = Path().apply {
        moveTo(x + w / 2, y); lineTo(x + w, y + h * 0.18f); lineTo(x + w, y + h * 0.5f)
        quadraticTo(x + w, y + h * 0.85f, x + w / 2, y + h); quadraticTo(x, y + h * 0.85f, x, y + h * 0.5f)
        lineTo(x, y + h * 0.18f); close()
    }
    drawPath(p, accent.copy(alpha = 0.28f))
    drawPath(p, accent.copy(alpha = 0.9f), style = Stroke(1.2.dp.toPx()))
}

private fun DrawScope.waves(accent: Color) {
    val amp = size.height * 0.06f; val y0 = size.height * 0.78f; val step = size.height * 0.5f
    // 防御零尺寸或极小高度导致 x += step 无法推进而死循环生成海量 Path 节点
    if (size.width <= 0f || size.height <= 0f || step <= 0.5f) return
    val p = Path().apply {
        moveTo(0f, y0); var x = 0f
        while (x < size.width) { quadraticTo(x + step / 4, y0 - amp, x + step / 2, y0); quadraticTo(x + step * 3 / 4, y0 + amp, x + step, y0); x += step }
    }
    drawPath(p, accent.copy(alpha = 0.6f), style = Stroke(1.2.dp.toPx()))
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
    val r = 3.dp.toPx()
    if (size.width <= 0f || size.height <= 0f || r <= 0f) return
    var x = r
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
