package com.kingzcheung.xime.aime.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/** 混合模式皮肤：按组合成员派生。第 i 列按键用第 i % n 位成员的键色与样式。 */
data class ComboSkin(
    val gradient: List<Color>,
    val columnStyles: List<Pair<Color, KeyStyle>>,
    val functionKey: Pair<Color, KeyStyle>,
    val ringColors: List<Color>,
)

fun ComboSkin.styleForColumn(col: Int): Pair<Color, KeyStyle> = columnStyles[Math.floorMod(col, columnStyles.size)]

/** 成员主色往白色拉 40%：降饱和、提亮，铺底渐变不抢字。 */
fun comboSkin(themes: List<AimeTheme>): ComboSkin {
    require(themes.isNotEmpty()) { "combo needs members" }
    return ComboSkin(
        gradient = themes.map { lerp(it.primary, Color.White, 0.4f) },
        columnStyles = themes.map { it.light.keyBg to it.keyStyle },
        functionKey = themes[0].light.specialKey to themes[0].keyStyle,
        ringColors = themes.map { it.primary },
    )
}
