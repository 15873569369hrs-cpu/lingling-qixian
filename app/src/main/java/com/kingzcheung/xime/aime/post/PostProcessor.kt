package com.kingzcheung.xime.aime.post

import com.kingzcheung.xime.aime.persona.PersonaSpec
import com.kingzcheung.xime.aime.rules.Rules
import com.kingzcheung.xime.aime.util.cpLen
import com.kingzcheung.xime.aime.util.cpTake
import kotlin.random.Random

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
        return if (idx > 0) cut.substring(0, idx + 1) else cut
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
        t = when {
            persona.id == "gpt" -> Rules.gptFix(t)
            persona.id == "gemini" -> Rules.geminiFix(t)
            persona.id == "deepseek" -> Rules.deepseekFix(t)
            persona.id == "grok" -> Rules.grokFix(t)
            persona.isMix -> {
                val ids = Rules.validateMixIds(mixIds)
                if (Rules.countPersonasMarked(t, ids) < minOf(3, ids.size)) {
                    Rules.ruleTransform(persona, t, Random(src.cpLen), ids)
                } else t
            }
            else -> t
        }
        return PostResult(truncate(t, limit + FIX_HEADROOM), false)
    }
}
