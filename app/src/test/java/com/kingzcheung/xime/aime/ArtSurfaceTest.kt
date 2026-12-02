package com.kingzcheung.xime.aime

import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.kingzcheung.xime.aime.theme.artColorScheme
import com.kingzcheung.xime.aime.theme.artClipboardCardFill
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 用户 12-02：立绘皮肤下剪切板卡片纯黑、看不清字——透明 surface 被补成不透明时变成了黑色。 */
class ArtSurfaceTest {
    private val base = lightColorScheme(surface = Color(0xFFF7F2FA), background = Color(0xFFFAF7FF))

    @Test
    fun artSurfaceIsSeeThroughButKeepsItsColor() {
        val art = artColorScheme(base)
        assertEquals(0f, art.surface.alpha)
        assertEquals(0f, art.background.alpha)
        // 别处把 surface 补成不透明（copy(alpha = 1f)）时，得到的是原底色，不是黑色。
        assertEquals(base.surface, art.surface.copy(alpha = 1f))
        assertEquals(base.background, art.background.copy(alpha = 1f))
    }

    @Test
    fun clipboardCardOnArtIsTranslucentGlassOfTheSolidCardColor() {
        val solid = Color(0xFFEDE8F2)
        val glass = artClipboardCardFill(art = true, solid = solid)
        assertTrue(glass.alpha in 0.55f..0.85f)
        assertEquals(solid, glass.copy(alpha = 1f))
        assertEquals(solid, artClipboardCardFill(art = false, solid = solid))
    }
}
