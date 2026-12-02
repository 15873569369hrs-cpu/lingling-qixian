package com.kingzcheung.xime.aime.service

/** 发去转换的那段文字；range 是输入框里的 UTF-16 下标，回填时按它替换。 */
data class Snapshot(val text: String, val range: IntRange, val truncated: Boolean)

object FieldSnapshot {
    const val MAX_CODE_POINTS = 500

    /** [whole] 为整框文字及其范围（拿不到时为 null，退回光标前文字）。超过 500 码点只取前 500。 */
    fun take(whole: Pair<String, IntRange>?, beforeCursor: () -> String?): Snapshot? {
        val (text, start) = whole?.let { it.first to it.second.first } ?: (beforeCursor() ?: return null) to 0
        if (text.isBlank()) return null
        val cps = text.codePointCount(0, text.length)
        if (cps <= MAX_CODE_POINTS) return Snapshot(text, start until start + text.length, false)
        val end = text.offsetByCodePoints(0, MAX_CODE_POINTS)
        return Snapshot(text.substring(0, end), start until start + end, true)
    }
}

/** 自动替换后的撤销：只有写进去的那段还原样在原位时才撤销，避免覆盖用户后来打的字。 */
data class UndoReplace(val original: String, val start: Int, val written: String) {
    val writtenRange: IntRange get() = start until start + written.length

    fun canUndo(current: Pair<String, IntRange>?): Boolean {
        val (text, range) = current ?: return false
        val local = start - range.first
        return local >= 0 && text.startsWith(written, local)
    }
}

/** 回填前确认输入框内容没被改过：被改了就不覆盖，提示「内容已变化」。 */
object ReplaceGuard {
    fun canReplace(snapshot: Snapshot, current: Pair<String, IntRange>?): Boolean {
        val (text, range) = current ?: return false
        if (!snapshot.truncated) return text == snapshot.text && range.first == snapshot.range.first
        val off = snapshot.range.first - range.first
        return off >= 0 && text.startsWith(snapshot.text, off)
    }
}
