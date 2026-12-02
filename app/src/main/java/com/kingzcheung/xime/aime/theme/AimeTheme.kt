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
)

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

fun AimeTheme.toColorScheme(): KeyboardColorScheme = KeyboardColorScheme(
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
