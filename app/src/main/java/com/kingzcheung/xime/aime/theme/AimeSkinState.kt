package com.kingzcheung.xime.aime.theme

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf

/** KeyButton 读取的当前 AI 娘样式；keyStyle 为 null 表示当前不是 AI 娘皮肤，不加装饰。 */
object AimeSkinState {
    private val _keyStyle = mutableStateOf<KeyStyle?>(null)
    private val _combo = mutableStateOf<ComboSkin?>(null)
    private val _accent = mutableStateOf(androidx.compose.ui.graphics.Color.Unspecified)
    val keyStyle: State<KeyStyle?> = _keyStyle
    val combo: State<ComboSkin?> = _combo
    val accent: State<androidx.compose.ui.graphics.Color> = _accent
    private val _art = mutableStateOf(false)
    private val _effects = mutableStateOf(false)
    /** 当前是立绘玻璃皮肤：普通键只画玻璃，人格装饰只留在空格/回车/功能键。 */
    val art: State<Boolean> = _art
    /** 立绘皮肤且光效开着：键缝光改彩虹色并强制打开，按下有光晕。 */
    val effects: State<Boolean> = _effects
    /** 由 AimeController 按偏好设置；sync 时生效。 */
    @Volatile var effectsWanted: Boolean = true

    /** 按键盘主题 id 同步：aime_<id> 启用对应样式；aime_chaos 用 [mixIds] 派生组合皮肤。 */
    fun sync(themeId: String, mixIds: List<String>) {
        val t = AimeThemeLoader.themes[themeId.removePrefix(AIME_THEME_PREFIX)]
        if (!themeId.startsWith(AIME_THEME_PREFIX) || t == null) {
            _keyStyle.value = null; _combo.value = null; _art.value = false; _effects.value = false; return
        }
        _art.value = t.background != null
        _effects.value = t.background != null && effectsWanted
        _keyStyle.value = t.keyStyle
        _accent.value = t.primary
        _combo.value = if (t.id == "chaos") mixIds.mapNotNull { AimeThemeLoader.themes[it] }.takeIf { it.size >= 2 }?.let(::comboSkin) else null
    }
}

/** 当前按键应使用的样式：混合皮肤按键名散列取"列"，让不同键落到不同成员的样式。 */
fun aimeStyleFor(label: String): KeyStyle? {
    val base = AimeSkinState.keyStyle.value ?: return null
    val combo = AimeSkinState.combo.value ?: return base
    return combo.styleForColumn(label.hashCode()).second
}

fun isSpaceLabel(label: String): Boolean = label.isBlank() || label == "空格" || label.equals("space", true)
fun isEnterLabel(label: String): Boolean = label in setOf("回车", "换行", "发送", "确定", "⏎", "↵") || label.equals("enter", true)
