package com.kingzcheung.xime.aime.theme

import androidx.compose.ui.graphics.Color

/** 立绘皮肤的炫彩光效：键缝光按时间在彩虹色里轮转（每帧只在光层里取色，不触发重组）。 */
object AimeFx {
    /** 色相转一整圈的时间。 */
    const val CYCLE_NANOS = 6_000_000_000L

    /** 偏亮的彩虹色（浅色皮肤上也看得清），[nanos] 为任意单调时钟。 */
    fun rainbow(nanos: Long): Color {
        val hue = ((nanos % CYCLE_NANOS).toFloat() / CYCLE_NANOS) * 360f
        return Color.hsv(hue, 0.55f, 1f)
    }

    /** 玻璃键边缘的色散：一圈柔和的彩虹（静态，按尺寸缓存）。 */
    val DISPERSION = listOf(
        Color(0xFFFF9AC8), Color(0xFFFFD58A), Color(0xFFB8F5A0), Color(0xFF8FE3FF), Color(0xFFB79BFF), Color(0xFFFF9AC8),
    )
}
