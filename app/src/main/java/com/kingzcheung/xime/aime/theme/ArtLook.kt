package com.kingzcheung.xime.aime.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/** 应用页正铺着人格立绘时为 true（Theme.kt 提供）；设置卡片据此改成透明线框。 */
val LocalArtBackdrop = staticCompositionLocalOf { false }

data class CardLook(val fill: Color, val stroke: Color?, val divider: Color? = null)

/**
 * 立绘背景下卡片完全透明、不画外框，只在底边留一道浅浅的分隔线（用户 12-02「线框外围一圈也删掉，只留浅浅的分隔线」）；
 * 没有立绘时照旧实底、无分隔线。[stroke] 保留给以后需要外框的样式，现在两种情况都不画。
 */
fun cardLook(art: Boolean, fill: Color, outline: Color): CardLook =
    if (art) CardLook(Color.Transparent, null, outline.copy(alpha = 0.25f)) else CardLook(fill, null)

/** 卡片底：立绘背景下透明 + 底边浅分隔线，否则照旧实底。 */
@Composable
fun Modifier.artCardSurface(shape: Shape, fill: Color): Modifier {
    val look = cardLook(LocalArtBackdrop.current, fill, MaterialTheme.colorScheme.outline)
    val base = clip(shape).background(look.fill)
    val framed = if (look.stroke != null) base.border(1.dp, look.stroke, shape) else base
    val line = look.divider ?: return framed
    return framed.drawBehind {
        val w = 1.dp.toPx()
        drawLine(line, Offset(0f, size.height - w / 2), Offset(size.width, size.height - w / 2), w)
    }
}

/** 图标底块：立绘背景下什么都不画（只留图标），否则照旧淡底。 */
@Composable
fun Modifier.artIconTile(shape: Shape, fill: Color): Modifier =
    if (LocalArtBackdrop.current) this else clip(shape).background(fill)

/**
 * 立绘上唯一的一层蒙雾（用户 12-02「背景调亮一点，蒙雾再浅一点」「两层叠加就看不清背景」）：
 * 页面底色和标题栏在立绘模式下全透明，只由这一层保证文字可读。
 */
fun appWash(dark: Boolean): Color = if (dark) Color(0xFF0E0D12).copy(alpha = 0.45f) else Color.White.copy(alpha = 0.32f)

/** 立绘背景下透明标题栏的那一截不画列表内容（只透出立绘）；没有立绘时原样，列表照旧从实底标题栏下面滑过。 */
fun clipUnderBar(art: Boolean, top: androidx.compose.ui.unit.Dp): Modifier =
    if (!art) Modifier else Modifier.drawWithContent {
        drawContext.canvas.save()
        drawContext.canvas.clipRect(0f, top.toPx(), size.width + 10_000f, size.height + 10_000f)
        drawContent()
        drawContext.canvas.restore()
    }

/** 立绘皮肤里普通字母键的少量差异：大部分纯玻璃，少数淡淡染一层人格色或带一颗小星光。 */
enum class GlassVariant { PLAIN, TINT, SPARKLE }

fun glassVariant(label: String): GlassVariant {
    val c = label.lowercase().firstOrNull()?.code ?: return GlassVariant.PLAIN
    return when ((c * 7 + 3) % 9) {
        0, 1 -> GlassVariant.TINT
        2, 3 -> GlassVariant.SPARKLE
        else -> GlassVariant.PLAIN
    }
}
