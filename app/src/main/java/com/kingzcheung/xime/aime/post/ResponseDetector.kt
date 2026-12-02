package com.kingzcheung.xime.aime.post

/** 判断模型输出是不是在"回应"原句。逐条对应 tools/aime_py/detect.py。 */
object ResponseDetector {
    private val PREFIXES = listOf(
        "我理解你", "我明白你", "我能理解", "理解你的", "作为AI", "作为一个AI", "作为人工智能", "作为一个人工智能", "作为助手", "作为一个助手",
        "对不起，我", "不好意思，我", "建议你", "别担心", "不用担心", "谢谢你的", "感谢你的分享", "辛苦啦", "辛苦了",
    )
    private val ANYWHERE = listOf("建议你", "你可以试试", "要不要先", "别太难过", "抱抱你", "你呢", "无法回答")
    private val EMPATHY = Regex("你的(担心|情绪|疲惫|感受|心情)")
    private val QUESTION_END = Regex("[？?][\\s\\p{Z}]*$")

    fun isResponse(src: String, out: String): Boolean {
        val s = src.trim()
        val o = out.trim()
        if (PREFIXES.any { o.startsWith(it) && !s.startsWith(it) }) return true
        if (o.startsWith("你可以") && !s.startsWith("你可以") && !QUESTION_END.containsMatchIn(o)) return true
        if (ANYWHERE.any { it in o && it !in s }) return true
        if (QUESTION_END.containsMatchIn(s) && "？" !in o && "?" !in o) return true
        EMPATHY.find(o)?.let { if (it.value !in s) return true }
        return false
    }
}
