package com.kingzcheung.xime.aime.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.kingzcheung.xime.ui.theme.KeyboardColorScheme
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class AimePalette(
    val keyboardBg: Color, val keyBg: Color, val keyText: Color,
    val specialKey: Color, val specialKeyText: Color, val accent: Color, val candidateText: Color,
)

data class AimeTheme(
    val id: String, val name: String, val keyStyle: KeyStyle, val primary: Color,
    val light: AimePalette, val dark: AimePalette,
    /** 键盘立绘背景（CyIME 主题图片路径，见 KeyboardTheme.resolveThemeImagePath）；null = 纯色旧皮肤。 */
    val background: String? = null,
    /** 应用内页面背景（同上，竖图）。 */
    val appBackground: String? = null,
)

/** 混合模式按成员顺序拼的竖条立绘背景，运行时生成在 files/aime/combo/ 下。 */
fun comboBackgroundPath(ids: List<String>): String = "/aime/combo/" + ids.joinToString("-") + ".webp"

/** 立绘皮肤的遮罩：浅色用白色提亮（用户偏好明亮），深色压暗保证按键文字可读。 */
internal const val ART_WASH_LIGHT = 0.24f
internal const val ART_WASH_DARK = 0.42f

fun parseHexColor(s: String): Color {
    val h = s.removePrefix("#")
    require(h.length == 6 || h.length == 8) { "bad color: $s" }
    val v = h.toLong(16)
    return if (h.length == 6) Color(0xFF000000 or v) else Color(v)
}

private fun palette(o: JsonObject): AimePalette {
    fun c(k: String) = parseHexColor(o.getValue(k).jsonPrimitive.content)
    return AimePalette(c("keyboardBg"), c("keyBg"), c("keyText"), c("specialKey"), c("specialKeyText"), c("accent"), c("candidateText"))
}

/** 与 tools/themes/make_themes.py 的 dark_of 相同的推导。 */
internal fun deriveDark(primary: Color): AimePalette {
    val fg = Color(0xFFF2EEF6)
    return AimePalette(
        keyboardBg = lerp(primary, Color(0xFF121016), 0.86f),
        keyBg = lerp(primary, Color(0xFF2A2630), 0.78f),
        keyText = fg,
        specialKey = lerp(primary, Color.Black, 0.45f),
        specialKeyText = Color.White,
        accent = primary,
        candidateText = fg,
    )
}

fun parseAimeTheme(json: String): AimeTheme {
    val o = Json.parseToJsonElement(json).jsonObject
    val primary = parseHexColor(o.getValue("primary").jsonPrimitive.content)
    val light = palette(o.getValue("light").jsonObject)
    return AimeTheme(
        id = o.getValue("id").jsonPrimitive.content,
        name = o.getValue("name").jsonPrimitive.content,
        keyStyle = KeyStyle.of(o["keyStyle"]?.jsonPrimitive?.content),
        primary = primary,
        light = light,
        dark = o["dark"]?.jsonObject?.let(::palette) ?: deriveDark(primary),
    )
}

const val AIME_THEME_PREFIX = "aime_"

fun AimeTheme.toColorScheme(): KeyboardColorScheme = if (background != null) artScheme(background) else solidScheme()

/**
 * 立绘玻璃皮肤：背景是人格立绘，按键是半透明玻璃（大部分键只剩玻璃，个性化只留在空格/回车/功能键），
 * 液态玻璃折射和色散交给 CyIME 的液态玻璃（AimeSkinPreset 一起打开）。
 */
private fun AimeTheme.artScheme(src: String): KeyboardColorScheme = solidScheme().copy(
    keyboardBackground = com.kingzcheung.xime.settings.BackgroundConfig(
        // 立绘顶对齐：脸在卡片里，图片下半截留给卡片下面的导航条接着用（不再镜像）。
        type = "image", src = src, fit = "cover", alignY = 0f,
        overlayAlpha = ART_WASH_LIGHT, overlayColor = 0xFFFFFF,
        overlayAlphaDark = ART_WASH_DARK, overlayColorDark = 0x000000,
    ),
    keyBgLight = Color.White.copy(alpha = 0.30f),
    keyBgDark = Color.White.copy(alpha = 0.12f),
    specialKeyLight = lerp(Color.White, primary, 0.35f).copy(alpha = 0.45f),
    specialKeyDark = primary.copy(alpha = 0.35f),
    candidateBarBgLight = Color.White.copy(alpha = 0.35f),
    candidateBarBgDark = Color.Black.copy(alpha = 0.30f),
)

private fun AimeTheme.solidScheme(): KeyboardColorScheme = KeyboardColorScheme(
    id = AIME_THEME_PREFIX + id,
    name = "AI 娘 · $name",
    specialKeyLight = light.specialKey, specialKeyDark = dark.specialKey,
    accentLight = light.accent, accentDark = dark.accent,
    surfaceLight = light.keyboardBg, surfaceDark = dark.keyboardBg,
    keyboardBgLight = light.keyboardBg, keyboardBgDark = dark.keyboardBg,
    keyBgLight = light.keyBg, keyBgDark = dark.keyBg,
    candidateBarBgLight = light.keyboardBg, candidateBarBgDark = dark.keyboardBg,
    keyTextColorLight = light.keyText, keyTextColorDark = dark.keyText,
    candidateTextColorLight = light.candidateText, candidateTextColorDark = dark.candidateText,
    candidateSelectedTextColorLight = light.accent, candidateSelectedTextColorDark = dark.accent,
    dividerColorLight = lerp(light.keyboardBg, light.keyText, 0.15f),
    dividerColorDark = lerp(dark.keyboardBg, dark.keyText, 0.15f),
    useThemeColors = true,
    specialKeyTextColorLight = light.specialKeyText, specialKeyTextColorDark = dark.specialKeyText,
)
