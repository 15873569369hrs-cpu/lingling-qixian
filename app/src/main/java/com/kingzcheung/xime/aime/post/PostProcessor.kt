package com.kingzcheung.xime.aime.post

import com.kingzcheung.xime.aime.persona.PersonaSpec
import com.kingzcheung.xime.aime.rules.Rules
import com.kingzcheung.xime.aime.util.cpLen
import com.kingzcheung.xime.aime.util.cpTake

data class PostResult(val text: String, val needsRetry: Boolean, val reason: String? = null)

/** 模型输出清洗与后处理。逐条对应 tools/aime_py/post.py；长度一律按码点。 */
object PostProcessor {
    const val MIN_LIMIT = 24
    const val FIX_HEADROOM = 12
    private const val TRUNC_PUNCT = "。！？!?…"
    /** Unicode 空白。Android 的 ICU 正则不支持 Unicode 字符类内联标志，改用显式字符类，JVM 与 ICU 行为一致。 */
    private const val WS = "[\\s\\p{Z}]"
    private val LABEL = Regex("^$WS*(改写后?|输出|结果|转换后?|候选\\p{Nd}*)$WS*[:：]$WS*")
    private val NUMBERING = Regex("^$WS*(\\p{Nd}+$WS*[.、)）](?!\\p{Nd})|[-*•](?=$WS))$WS*")
    private val QUOTES = listOf("「" to "」", "“" to "”", "\"" to "\"", "‘" to "’", "'" to "'", "『" to "』")
    private val FORBIDDEN_EQUIV = mapOf("抱歉" to listOf("抱歉", "对不起", "不好意思"))

    // 照抄判定（对应 post.py copies_source）：去掉标点和口癖后，原句 ≥ COPY_MIN_LEN 字，
    // 且改写里有连续一段和原句相同、长度 ≥ 原句的 COPY_RATIO，就算照抄。
    const val COPY_MIN_LEN = 8
    const val COPY_RATIO = 0.7
    /** 软失败：再问一次模型；两次都这样就用模型输出，不退回原文 / 本地规则。 */
    val SOFT_REASONS = setOf("copied", "mix_weak", "too_long")
    private val MARKER_WORDS = Rules.CHAOS_MARKERS.values.flatten().filter { it.cpLen > 1 }.toSet().sortedByDescending { it.length }

    private fun core(s: String): IntArray = s.codePoints().filter { Character.isLetterOrDigit(it) }.toArray()

    private fun longestCommon(a: IntArray, b: IntArray): Int {
        var best = 0
        var prev = IntArray(b.size + 1)
        for (ca in a) {
            val cur = IntArray(b.size + 1)
            for (j in 1..b.size) if (ca == b[j - 1]) { cur[j] = prev[j - 1] + 1; if (cur[j] > best) best = cur[j] }
            prev = cur
        }
        return best
    }

    fun copiesSource(src: String, out: String): Boolean {
        val s = core(src)
        if (s.size < COPY_MIN_LEN) return false
        var o = out.replace("本猫猫", "我")
        for (w in MARKER_WORDS) o = o.replace(w, "")
        return longestCommon(s, core(o)) >= kotlin.math.ceil(COPY_RATIO * s.size).toInt()
    }

    fun clean(raw: String): List<String> {
        val lines = raw.trim().lines().filter { it.isNotBlank() }
        val multi = lines.size > 1
        val out = mutableListOf<String>()
        for (line in lines) {
            var s = LABEL.replaceFirst(line, "")
            if (multi) s = NUMBERING.replaceFirst(s, "")
            s = s.trim()
            for ((a, b) in QUOTES) {
                if (s.length >= 2 && s.startsWith(a) && s.endsWith(b)) s = s.substring(a.length, s.length - b.length).trim()
            }
            if (s.isNotEmpty()) out += s
        }
        return out
    }

    fun lengthLimit(persona: PersonaSpec, src: String): Int =
        maxOf(MIN_LIMIT, (persona.maxLengthRatio * maxOf(src.trim().cpLen, 10)).toInt())

    fun truncate(text: String, limit: Int): String {
        if (text.cpLen <= limit) return text
        val cut = text.cpTake(limit)
        val idx = TRUNC_PUNCT.maxOf { cut.lastIndexOf(it) }
        if (idx > 0) return cut.substring(0, idx + 1)
        // 没有句末标点：退到最后一个逗号/分号，补成句号，别停在半句话中间
        val comma = "，,；;".maxOf { cut.lastIndexOf(it) }
        return if (comma > 0) cut.substring(0, comma) + "。" else cut
    }

    fun process(persona: PersonaSpec, src: String, out: String, mixIds: List<String>? = null): PostResult {
        var t = out.trim()
        for (w in persona.forbidden) {
            if (w in t && FORBIDDEN_EQUIV[w].orEmpty().ifEmpty { listOf(w) }.none { it in src }) {
                return PostResult(src, true, "forbidden:$w")
            }
        }
        val limit = lengthLimit(persona, src)
        if (t.cpLen > limit) return PostResult(truncate(t, limit), true, "too_long")
        if (copiesSource(src, t)) return PostResult(t, true, "copied")
        // 只保留标点类修正；不再强加"需要指出的是""极其"或用规则补口癖——那正是在原文外面套话（用户 12-02）
        t = when {
            persona.id == "deepseek" -> Rules.deepseekFix(t)
            persona.id == "grok" -> Rules.grokFix(t)
            persona.isMix -> {
                val ids = Rules.validateMixIds(mixIds)
                if (Rules.countPersonasMarked(t, ids) < minOf(3, ids.size)) return PostResult(t, true, "mix_weak")
                t
            }
            else -> t
        }
        return PostResult(truncate(t, limit + FIX_HEADROOM), false)
    }
}
