package com.kingzcheung.xime.aime

import com.kingzcheung.xime.aime.post.PostProcessor
import com.kingzcheung.xime.aime.post.ResponseDetector
import com.kingzcheung.xime.aime.prompt.PromptBuilder
import com.kingzcheung.xime.aime.rules.Rules
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 与 Python 参考实现（tools/aime_py）逐字对拍。 */
class GoldenParityTest {
    private val golden = AimeTestData.resource("golden/golden.json").jsonObject
    private val repo = AimeTestData.repo

    @Test
    fun promptsMatchPythonExactly() {
        val cases = golden["prompts"]!!.jsonArray
        assertEquals(72, cases.size)
        for (c in cases.map { it.jsonObject }) {
            val p = repo.get(c["persona"]!!.jsonPrimitive.content)!!
            val mix = c["mixIds"]!!.let { if (it is JsonNull) null else it.jsonArray.map { e -> e.jsonPrimitive.content } }
            val msgs = PromptBuilder.build(p, c["text"]!!.jsonPrimitive.content,
                variants = c["variants"]!!.jsonPrimitive.int, mixIds = mix) { id -> repo.get(id)!! }
            val expected = c["messages"]!!.jsonArray.map { it.jsonObject }
            assertEquals(expected.size, msgs.size)
            for ((m, e) in msgs.zip(expected)) {
                assertEquals(e["role"]!!.jsonPrimitive.content, m.role)
                assertEquals("${p.id} $mix ${c["text"]}", e["content"]!!.jsonPrimitive.content, m.content)
            }
        }
    }

    @Test
    fun postMatchesPython() {
        for (c in golden["post"]!!.jsonArray.map { it.jsonObject }) {
            val p = repo.get(c["persona"]!!.jsonPrimitive.content)!!
            val src = c["src"]!!.jsonPrimitive.content
            val r = PostProcessor.process(p, src, c["raw"]!!.jsonPrimitive.content)
            assertEquals(c.toString(), c["limit"]!!.jsonPrimitive.int, PostProcessor.lengthLimit(p, src))
            assertEquals(c.toString(), c["needsRetry"]!!.jsonPrimitive.boolean, r.needsRetry)
            if (p.isMix) {  // 补口癖用随机数，Kotlin 与 Python 序列不同：只比性质
                // 每个分句至多补一种口癖：门槛是 min(3, 分句数)
                val clauses = Regex("[^，,。！？!?；;]+[，,。！？!?；;]?").findAll(c["raw"]!!.jsonPrimitive.content).count()
                assertTrue(r.text, Rules.countPersonasMarked(r.text, null) >= minOf(3, clauses))
            } else {
                assertEquals(c.toString(), c["text"]!!.jsonPrimitive.content, r.text)
            }
        }
    }

    @Test
    fun cleanMatchesPython() {
        for (c in golden["clean"]!!.jsonArray.map { it.jsonObject }) {
            val expected = c["out"]!!.jsonArray.map { it.jsonPrimitive.content }
            assertEquals(expected, PostProcessor.clean(c["raw"]!!.jsonPrimitive.content))
        }
    }

    @Test
    fun sharedPostCases() {
        for (c in AimeTestData.resource("post_cases.json").jsonArray.map { it.jsonObject }) {
            val r = PostProcessor.process(repo.get(c["persona"]!!.jsonPrimitive.content)!!,
                c["src"]!!.jsonPrimitive.content, c["raw"]!!.jsonPrimitive.content)
            assertEquals(c["name"].toString(), c["needs_retry"]!!.jsonPrimitive.boolean, r.needsRetry)
            if (!r.needsRetry) assertEquals(c["name"].toString(), c["expect"]!!.jsonPrimitive.content, r.text)
        }
    }

    @Test
    fun sharedDetectCases() {
        for (c in AimeTestData.resource("detect_cases.json").jsonArray.map { it.jsonObject }) {
            assertEquals(c.toString(), c["response"]!!.jsonPrimitive.boolean,
                ResponseDetector.isResponse(c["src"]!!.jsonPrimitive.content, c["out"]!!.jsonPrimitive.content))
        }
    }
}
