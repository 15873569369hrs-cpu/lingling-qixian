package com.kingzcheung.xime.aime.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/** 应用页正铺着人格立绘时为 true（Theme.kt 提供）；设置卡片据此改成透明线框。 */
val LocalArtBackdrop = staticCompositionLocalOf { false }

data class CardLook(val fill: Color, val stroke: Color?)

/** 立绘背景下卡片只留线框和文字（用户 12-02）；没有立绘时照旧实底、无线框。 */
fun cardLook(art: Boolean, fill: Color, outline: Color): CardLook =
    if (art) CardLook(Color.Transparent, outline.copy(alpha = 0.6f)) else CardLook(fill, null)

/** 卡片底：立绘背景下透明 + 细线框，否则照旧实底。 */
@Composable
fun Modifier.artCardSurface(shape: Shape, fill: Color): Modifier {
    val look = cardLook(LocalArtBackdrop.current, fill, MaterialTheme.colorScheme.outline)
    val base = clip(shape).background(look.fill)
    return if (look.stroke != null) base.border(1.dp, look.stroke, shape) else base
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
