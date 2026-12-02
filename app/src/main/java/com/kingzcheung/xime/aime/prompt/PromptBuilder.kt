package com.kingzcheung.xime.aime.prompt

import com.kingzcheung.xime.aime.persona.PersonaSpec
import com.kingzcheung.xime.aime.rules.Rules

data class ChatMessage(val role: String, val content: String)

/** Prompt 构建。与 tools/aime_py/prompt.py 逐字一致（由 golden 测试锁定）。 */
object PromptBuilder {
    private val SKELETON = """你是一个"说话风格转换器"。用户会给你一句话，你要用【{name}】的说话风格把这句话重写一遍。

硬性要求：
1. 保持第一人称，说话人是用户本人。
2. 只改变用词、句式、标点和口头禅，不改变原意、不增加新信息、不削弱情绪。必须真正转译：用这个人格自己的思路和说法把意思重新组织一遍，换词、换句式、换语序；除了时间、数字、人名，不要原样照搬原句里的长片段。
3. 不要回应这句话，不要评价，不要解释，不要提问，不要加任何前后缀。口头禅要揉进句子里，不要每次都用同一个开头，也不要只在原句前后各套一句话。
4. 只输出改写后的那一句话。
5. 长度不超过原句的 {ratio} 倍。
6. 如果原句是问句，改写后仍然是"我"在向对方提问，必须保留问号，绝不能替对方回答。
7. 原句里的时间、数字、人名、事情一个都不能丢，也不能改。
8. 如果原句只是"嗯""哦""好"这类语气词，只改写成同样简短的语气，不要扩写成回应。{extra}

风格参考样例：
{samples}

错误示范（禁止这样做——这是在回应原句，不是改写原句）：
{neg_src} → {neg_out}

风格特征：
{style}"""

    /** 照抄重试时追加的一轮对话（用户 12-02「只是在原文外面加了一圈文字」）。与 prompt.py RETRY_COPIED 一致。 */
    const val RETRY_COPIED = "这一版几乎是照抄原句、只在前后加了口癖。请把意思彻底换个说法重写：换词、换句式、换语序，只输出改写后的那一句话。"
    private const val MIX_RULE = "\n10. 把原句按标点切成分句，每个分句随机使用以下 {n} 种风格之一：{names}。各风格示例：\n{examples}\n风格之间不要过渡，口癖可以互相打架、自相矛盾，但每个分句的意思必须来自原句。"

    /** 一次性替换所有 {key}，替换值里的花括号不会被再次展开（与 Python str.format 一致）。 */
    private fun format(template: String, values: Map<String, String>): String =
        Regex("\\{(\\w+)\\}").replace(template) { m -> values[m.groupValues[1]] ?: m.value }

    fun build(
        persona: PersonaSpec,
        text: String,
        variants: Int = 1,
        mixIds: List<String>? = null,
        members: (String) -> PersonaSpec,
    ): List<ChatMessage> {
        var extra = ""
        if (variants > 1) extra += "\n9. 给出 $variants 个不同的改写，每行一个，不要编号。"
        var samples = persona.samples
        var style = persona.styleDescription
        if (persona.isMix) {
            val ms = Rules.validateMixIds(mixIds).map(members)
            val names = ms.joinToString("、") { it.displayName }
            val examples = ms.flatMap { m -> m.samples.take(2).map { (s, o) -> "【${m.displayName}】$s → $o" } }.joinToString("\n")
            extra += format(MIX_RULE, mapOf("n" to ms.size.toString(), "names" to names, "examples" to examples))
            style = style.replace("{names}", names)
            if (mixIds != null) samples = emptyList()
        }
        val system = format(SKELETON, mapOf(
            "name" to persona.displayName,
            "ratio" to persona.maxLengthRatio.toString(),
            "extra" to extra,
            "samples" to samples.joinToString("\n") { (s, o) -> "$s → $o" }.ifEmpty { "（见下方各风格示例）" },
            "neg_src" to persona.negativeExample.first,
            "neg_out" to persona.negativeExample.second,
            "style" to style,
        ))
        return listOf(ChatMessage("system", system), ChatMessage("user", "原句：$text"))
    }
}
