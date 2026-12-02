package com.kingzcheung.xime.aime

import androidx.compose.ui.graphics.Color
import com.kingzcheung.xime.aime.theme.GlassVariant
import com.kingzcheung.xime.aime.theme.appWash
import com.kingzcheung.xime.aime.theme.cardLook
import com.kingzcheung.xime.aime.theme.glassVariant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtLookTest {
    private val fill = Color(0xFFEEEEEE)
    private val outline = Color(0xFF777777)

    @Test
    fun artCardsAreTransparentWithOnlyAFaintDivider() {
        // 用户 12-02：去掉外围线框，只留浅浅的分隔线
        val look = cardLook(art = true, fill = fill, outline = outline)
        assertEquals(Color.Transparent, look.fill)
        assertNull(look.stroke)
        val divider = look.divider
        assertNotNull(divider)
        assertTrue(divider!!.alpha in 0.1f..0.35f)
    }

    @Test
    fun plainCardsKeepTheirFillAndHaveNoOutline() {
        val look = cardLook(art = false, fill = fill, outline = outline)
        assertEquals(fill, look.fill)
        assertNull(look.stroke)
        assertNull(look.divider)
    }

    @Test
    fun letterKeysGetAStableSmallVariation() {
        val letters = ('a'..'z').map { it.toString() }
        assertEquals(letters.map(::glassVariant), letters.map(::glassVariant))
        val counts = letters.groupingBy(::glassVariant).eachCount()
        // 大部分保持纯玻璃，只有少量键带差异
        assertTrue(counts.getValue(GlassVariant.PLAIN) > 13)
        assertTrue(counts.getValue(GlassVariant.TINT) in 3..8)
        assertTrue(counts.getValue(GlassVariant.SPARKLE) in 3..8)
        // 大小写同一个键，同一种样子
        assertEquals(glassVariant("q"), glassVariant("Q"))
    }

    @Test
    fun appHazeIsOneLightLayer() {
        // 用户 12-02：背景再亮一点、蒙雾再浅一点；页面和标题栏本身全透明，只剩这一层
        val light = appWash(dark = false)
        assertEquals(1f, light.red); assertEquals(1f, light.green); assertEquals(1f, light.blue)
        assertTrue(light.alpha in 0.2f..0.4f)
        val dark = appWash(dark = true)
        assertTrue(dark.red < 0.15f && dark.alpha in 0.3f..0.55f)
    }
}
