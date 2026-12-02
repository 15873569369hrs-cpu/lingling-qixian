package com.kingzcheung.xime.aime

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
}
