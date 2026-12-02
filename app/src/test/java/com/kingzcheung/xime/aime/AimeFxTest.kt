package com.kingzcheung.xime.aime

import com.kingzcheung.xime.aime.theme.AimeFx
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class AimeFxTest {
    @Test fun rainbowCyclesHue() {
        val a = AimeFx.rainbow(0L)
        assertNotEquals(a, AimeFx.rainbow(AimeFx.CYCLE_NANOS / 3))
        assertEquals(1f, a.alpha)
        assertEquals(a, AimeFx.rainbow(AimeFx.CYCLE_NANOS))
    }
}
