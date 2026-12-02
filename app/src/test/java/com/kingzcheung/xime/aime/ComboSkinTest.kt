package com.kingzcheung.xime.aime

import androidx.compose.ui.graphics.Color
import com.kingzcheung.xime.aime.theme.KeyStyle
import com.kingzcheung.xime.aime.theme.comboSkin
import com.kingzcheung.xime.aime.theme.parseAimeTheme
import com.kingzcheung.xime.aime.theme.styleForColumn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ComboSkinTest {
    private fun theme(id: String) = parseAimeTheme(File("src/main/assets/aime/themes/$id/theme.json").readText())
    private fun hsv(c: Color): FloatArray {
        val mx = maxOf(c.red, c.green, c.blue); val mn = minOf(c.red, c.green, c.blue)
        return floatArrayOf(if (mx == 0f) 0f else (mx - mn) / mx, mx)
    }

    @Test fun twoMemberCombo() {
        val g = theme("gemini"); val d = theme("deepseek")
        val skin = comboSkin(listOf(g, d))
        assertEquals(2, skin.gradient.size)
        skin.gradient.zip(listOf(g.primary, d.primary)).forEach { (c, p) ->
            assertTrue("value $c", hsv(c)[1] >= 0.85f)
            assertTrue("desaturated $c", hsv(c)[0] < hsv(p)[0])
        }
        assertEquals(g.light.keyBg to KeyStyle.CATPAW, skin.styleForColumn(0))
        assertEquals(d.light.keyBg to KeyStyle.LACE, skin.styleForColumn(1))
        assertEquals(g.light.keyBg to KeyStyle.CATPAW, skin.styleForColumn(2))
        assertEquals(g.light.specialKey to KeyStyle.CATPAW, skin.functionKey)
        assertEquals(listOf(g.primary, d.primary), skin.ringColors)
    }

    @Test fun sixMemberWraps() {
        val ids = listOf("claude", "gpt", "gemini", "deepseek", "grok", "doubao")
        val skin = comboSkin(ids.map(::theme))
        assertEquals(skin.styleForColumn(0), skin.styleForColumn(6))
        assertEquals(KeyStyle.BADGE, skin.styleForColumn(5).second)
    }
}
