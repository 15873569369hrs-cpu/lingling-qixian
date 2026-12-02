package com.kingzcheung.xime.ui.theme

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** 用户 12-02：键盘下面那条导航区把人物立绘上下镜像，出现倒着的头发。图片够长就接着画。 */
class ContinuedBelowCardTest {
    // 卡片 1272×950，在导航条坐标里位于它正上方；导航条高 170
    private val card = Rect(0f, -950f, 1272f, 0f)

    @Test fun tallTopAlignedPortraitContinuesInsteadOfMirroring() {
        val f = continuedBelowCard(1440f, 1600f, card, 170f, "cover", alignY = 0f)
        assertNotNull(f)
        // 和卡片里同一套摆法：顶边贴卡片顶，宽贴满
        assertEquals(-950f, f!!.top, 0.5f); assertEquals(1272f, f.width, 0.5f)
    }

    @Test fun shortImageFallsBackToMirror() {
        // 原来 1440×1200 居中裁：图片下沿只比卡片多出 55 左右，盖不住 170 的导航条
        assertNull(continuedBelowCard(1440f, 1200f, card, 170f, "cover"))
    }

    @Test fun fillAndNoneKeepOldBehaviour() {
        assertNull(continuedBelowCard(1440f, 4000f, card, 170f, "fill"))
        assertNull(continuedBelowCard(1440f, 4000f, card, 170f, "none"))
    }
}
