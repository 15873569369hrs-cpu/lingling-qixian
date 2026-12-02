package com.kingzcheung.xime.aime

import com.kingzcheung.xime.aime.theme.AimeThemeLoader
import com.kingzcheung.xime.aime.theme.comboBackgroundPath

import androidx.compose.ui.graphics.Color
import com.kingzcheung.xime.aime.theme.KeyStyle
import com.kingzcheung.xime.aime.theme.parseAimeTheme
import com.kingzcheung.xime.aime.theme.toColorScheme
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class AimeThemeTest {
    private fun json(id: String) = File("src/main/assets/aime/themes/$id/theme.json").readText()

    @Test fun parsesGemini() {
        val t = parseAimeTheme(json("gemini"))
        assertEquals(KeyStyle.CATPAW, t.keyStyle)
        val s = t.toColorScheme()
        assertEquals("aime_gemini", s.id)
        assertEquals(Color(0xFFFFFFFF), s.keyBgLight)
        assertEquals(Color(0xFF4D3A55), s.keyBgDark)
        assertEquals(Color(0xFF8E44AB), s.specialKeyLight)
    }

    @Test fun unknownStyleIsOutline() {
        assertEquals(KeyStyle.OUTLINE, KeyStyle.of("laser")); assertEquals(KeyStyle.OUTLINE, KeyStyle.of(null))
        val t = parseAimeTheme(json("gemini").replace("\"catpaw\"", "\"laser\""))
        assertEquals(KeyStyle.OUTLINE, t.keyStyle)
    }

    @Test fun missingDarkDerivedFromLight() {
        val src = """{"id":"x","name":"X","keyStyle":"badge","primary":"#6B7BEF",
          "light":{"keyboardBg":"#E8ECFB","keyBg":"#FFFFFF","keyText":"#1F2A6B","specialKey":"#4452C8","specialKeyText":"#FFFFFF","accent":"#6B7BEF","candidateText":"#1F2A6B"}}"""
        val s = parseAimeTheme(src).toColorScheme()
        assertEquals("aime_x", s.id)
        assert(s.keyBgDark != Color(0xFFFFFFFF)) { "dark keyBg should be derived, not copied" }
    }

    @Test fun allSevenParse() {
        for (id in listOf("claude", "gpt", "gemini", "deepseek", "grok", "doubao", "chaos"))
            assertEquals(id, parseAimeTheme(json(id)).id)
    }

    // —— 立绘玻璃皮肤 ——
    @Test fun artBackgroundMakesImageThemeWithGlassKeys() {
        val t = parseAimeTheme(json("claude")).copy(background = "aime/themes/claude/bg_keyboard.webp")
        val s = t.toColorScheme()
        val bg = s.keyboardBackground!!
        assertEquals("image", bg.type)
        assertEquals("aime/themes/claude/bg_keyboard.webp", bg.src)
        assertEquals("cover", bg.fit)
        assertEquals(0xFFFFFFL, bg.overlayColor)          // 浅色：白色提亮遮罩
        assertEquals(0x000000L, bg.overlayColorDark)      // 深色：压暗
        assert(bg.overlayAlpha!! in 0.1f..0.5f) { bg.overlayAlpha!! }
        assert(bg.overlayAlphaDark!! in 0.3f..0.7f) { bg.overlayAlphaDark!! }
        assert(s.keyBgLight.alpha < 0.5f && s.keyBgDark.alpha < 0.5f) { "glass keys must be translucent" }
        assert(s.candidateBarBgLight.alpha < 1f && s.candidateBarBgDark.alpha < 1f)
    }

    @Test fun noArtKeepsSolidTheme() {
        val s = parseAimeTheme(json("claude")).toColorScheme()
        assertEquals(null, s.keyboardBackground)
        assertEquals(1f, s.keyBgLight.alpha)
    }

    @Test fun artPathPrefersImportedPersona() {
        assertEquals("aime/themes/claude/bg_keyboard.webp", AimeThemeLoader.artPath("claude", "bg_keyboard.webp", inAssets = true, inUser = false))
        assertEquals("/aime/personas/x/bg_keyboard.webp", AimeThemeLoader.artPath("x", "bg_keyboard.webp", inAssets = true, inUser = true))
        assertEquals(null, AimeThemeLoader.artPath("x", "bg_keyboard.webp", inAssets = false, inUser = false))
    }

    @Test fun comboBackgroundPathFollowsMemberOrder() {
        assertEquals("/aime/combo/gemini-claude.webp", comboBackgroundPath(listOf("gemini", "claude")))
        assert(comboBackgroundPath(listOf("claude", "gemini")) != comboBackgroundPath(listOf("gemini", "claude")))
    }
}
