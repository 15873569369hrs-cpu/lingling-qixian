package com.kingzcheung.xime.aime.rules

import com.kingzcheung.xime.aime.persona.PersonaSpec
import com.kingzcheung.xime.aime.util.lastCodePoint
import kotlin.random.Random

/** 离线规则后端与各人格修正。逐条对应 tools/aime_py/rules.py。 */
object Rules {
    const val END_PUNCT = "。.！!？?…～~"
    const val CLAUSE_END = END_PUNCT + "，,、；;：:"
    private const val CLAUSE_SEP = "，,、；;：:"
    private val CLAUSE = Regex("[^，,。！？!?；;]+[，,。！？!?；;]?")

    val CHAOS_MARKERS: Map<String, List<String>> = linkedMapOf(
        "claude" to listOf("说真的", "确实", "我在想"),
        "gpt" to listOf("当然", "不过", "为避免误解", "需要说明的是", "这取决于", "需要指出的是", "更准确地说", "不能保证"),
        "gemini" to listOf("极其", "本猫猫"),
        "deepseek" to listOf("这话", "这事"),
        "grok" to listOf("大概", "？"),
        "doubao" to listOf("呀", "啦", "哦", "～"),
    )

    val GPT_HEDGES = listOf("当然", "不过", "为避免误解", "需要说明的是", "这取决于", "需要指出的是", "更进一步讲", "换句话说",
        "更准确地说", "有鉴于此", "尚不足以", "不能简单地", "这并不是", "前提下", "未必", "不构成",
        "不能断言", "不能保证", "最审慎", "阶段性")

    private val INTENSIFIER = Regex("非常|特别|很(?!多)|(?<!老)太(?![阳太空平极后子湖原监])|超(?![市人过出越车载声群])|真(?![的相实正理心])")
    private val ADJECTIVES = listOf("麻烦", "辛苦", "离谱", "重要", "清晰", "模糊", "精彩", "犀利", "明智", "牢靠", "敏感", "伤人",
        "开心", "难过", "香甜", "厉害", "无聊", "过分", "累", "困", "烦", "难", "饿", "冷", "热")
    private val WO_SINGLE = Regex("我(?!们)")
    private val EXCLAIM = Regex("[！!]")

    private val NOT_EMOJI = "，。！？～…".map { it.code }.toSet()

    /** 与 Python _is_emoji 相同的判定（U+2600 以上、非 CJK 基本区、非中文标点）。 */
    fun isEmoji(cp: Int): Boolean = cp >= 0x2600 && cp !in 0x4E00..0x9FFF && cp !in NOT_EMOJI

    private fun endsWithEmoji(t: String) = t.lastCodePoint()?.let { isEmoji(it) } ?: false

    /** None = 全部 6 位；否则去重后至少 2 位且都已知。 */
    fun validateMixIds(ids: List<String>?): List<String> {
        if (ids == null) return CHAOS_MARKERS.keys.toList()
        val d = ids.distinct()
        require(d.size >= 2 && d.all { it in CHAOS_MARKERS }) { "invalid mix combo: $ids" }
        return d
    }

    fun countPersonasMarked(text: String, ids: List<String>?): Int =
        validateMixIds(ids).count { pid -> CHAOS_MARKERS.getValue(pid).any { it in text } }

    fun countHedges(text: String): Int = GPT_HEDGES.count { it in text }

    // ---------- 各人格修正 ----------
    fun gptFix(text: String): String = if (countHedges(text) > 0) text else "需要指出的是，$text"

    fun geminiFix(text: String): String {
        var t = text
        if ("极其" !in t) {
            if (INTENSIFIER.containsMatchIn(t)) {
                t = INTENSIFIER.replaceFirst(t, "极其")
            } else {
                val hit = ADJECTIVES.filter { it in t }.map { t.indexOf(it) to it }
                    .minWithOrNull(compareBy({ it.first }, { it.second }))
                t = if (hit != null) {
                    t.substring(0, hit.first) + "极其" + t.substring(hit.first)
                } else {
                    val body = t.trimEnd { it in CLAUSE_END }
                    body + "，极其" + t.substring(body.length).trimStart { it in CLAUSE_SEP }
                }
            }
        }
        if ("本猫猫" !in t) {
            t = if (WO_SINGLE.containsMatchIn(t)) WO_SINGLE.replaceFirst(t, "本猫猫") else "本猫猫觉得，$t"
        }
        if (t.isNotEmpty() && endsWithEmoji(t)) return t
        val body = t.trimEnd { it in CLAUSE_END }
        val tail = t.substring(body.length)
        return body + if ("？" in tail || "?" in tail) "？！" else "！"
    }

    fun deepseekFix(text: String): String = EXCLAIM.replace(text, "。").replace("。。", "。")

    fun grokFix(text: String, force: Boolean = false): String {
        var t = EXCLAIM.replace(text, "。").replace("。。", "。")
        if (force || t.codePointCount(0, t.length) > 20) t = t.replace("，", "。").replace("。。", "。")
        return t
    }

    private fun endWith(text: String, suffix: String): String =
        if (text.isNotEmpty() && endsWithEmoji(text)) text else text.trimEnd { it in CLAUSE_END } + suffix

    // ---------- 规则后端 ----------
    private fun clauseWithMarker(pid: String, clause: String, rng: Random): String = when (pid) {
        "claude" -> listOf("说真的，", "确实，", "我在想，").random(rng) + clause
        "gpt" -> listOf("当然，", "不过，", "需要指出的是，", "更准确地说，").random(rng) + clause
        "gemini" -> geminiFix(clause)
        "deepseek" -> "这事，" + deepseekFix(clause)
        "grok" -> endWith(grokFix(clause), "？大概。")
        "doubao" -> endWith(clause, listOf("呀～", "啦～", "哦～").random(rng))
        else -> clause
    }

    fun ruleTransform(persona: PersonaSpec, text: String, rng: Random, mixIds: List<String>? = null): String {
        var t = text.trim()
        if (persona.isMix) {
            val clauses = CLAUSE.findAll(t).map { it.value }.toList().ifEmpty { listOf(t) }
            val order = validateMixIds(mixIds).shuffled(rng)
            return clauses.mapIndexed { i, c -> clauseWithMarker(order[i % order.size], c, rng) }.joinToString("")
        }
        return when (persona.id) {
            "claude" -> {
                t = EXCLAIM.replace(t, "。")
                if (t.startsWith("说真的") || t.startsWith("确实")) t else listOf("说真的，", "确实，").random(rng) + t
            }
            "gpt" -> {
                val tail = listOf("这并不是最终结论，在缺乏完整上下文的前提下，现在不能断言，也不能保证。",
                    "不过，单凭这一点尚不足以下结论，这取决于具体情况。",
                    "更准确地说，这只能反映阶段性表现，未必代表整体。").random(rng)
                listOf("需要指出的是，", "当然，").random(rng) + endWith(t, "。") + tail
            }
            "gemini" -> geminiFix(t)
            "deepseek" -> deepseekFix(t).let { if (it.startsWith("这") || it.startsWith("我")) it else "这事，$it" }
            "grok" -> grokFix(t, force = true)
            "doubao" -> endWith(t, listOf("呀～", "啦～", "哦～").random(rng))
            else -> t
        }
    }
}
