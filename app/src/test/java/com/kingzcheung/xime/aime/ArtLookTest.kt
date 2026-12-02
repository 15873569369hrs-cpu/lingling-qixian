package com.kingzcheung.xime.aime

import androidx.compose.ui.graphics.Color
import com.kingzcheung.xime.aime.theme.GlassVariant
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
    fun artCardsAreTransparentWithOutline() {
        val look = cardLook(art = true, fill = fill, outline = outline)
        assertEquals(Color.Transparent, look.fill)
        assertNotNull(look.stroke)
    }

    @Test
    fun plainCardsKeepTheirFillAndHaveNoOutline() {
        val look = cardLook(art = false, fill = fill, outline = outline)
        assertEquals(fill, look.fill)
        assertNull(look.stroke)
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
}
