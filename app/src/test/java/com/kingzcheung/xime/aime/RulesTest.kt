package com.kingzcheung.xime.aime

import com.kingzcheung.xime.aime.post.PostProcessor
import com.kingzcheung.xime.aime.post.ResponseDetector
import com.kingzcheung.xime.aime.rules.Rules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** 移植 tests/test_pipeline.py、test_mix_combo.py、test_gpt_defense.py、test_review_fixes.py 的规则部分。 */
class RulesTest {
    private val repo = AimeTestData.repo
    private fun p(id: String) = repo.get(id)!!
    private val long = "今天加班到十点，真的不想干了，老板还在群里发消息，我饭都没吃。"

    @Test fun gemini() {
        val out = Rules.ruleTransform(p("gemini"), "今天很累。", Random(1))
        assertTrue(out, "极其" in out && "本猫猫" in out && out.endsWith("！"))
    }

    @Test fun deepseekNoExclaim() {
        val out = Rules.ruleTransform(p("deepseek"), "我受够了！真的！", Random(1))
        assertFalse(out, "！" in out || "!" in out)
    }

    @Test fun grokShortClauses() {
        val out = Rules.ruleTransform(p("grok"), "今天加班到十点，真的不想干了，老板还在群里发消息！", Random(1))
        assertFalse(out, "！" in out || "，" in out)
    }

    @Test fun allPersonasKeepFacts() {
        for (persona in repo.all()) for (seed in 0 until 5) {
            val out = Rules.ruleTransform(persona, "明天 9:30 开会，PPT 还没做😭", Random(seed))
            assertTrue("${persona.id}: $out", "9:30" in out && "PPT" in out && "😭" in out)
        }
    }

    @Test fun chaosDefaultMixesThreePlus() {
        for (seed in 0 until 10) {
            val out = Rules.ruleTransform(p("chaos"), long, Random(seed))
            assertTrue(out, Rules.countPersonasMarked(out, null) >= 3)
        }
    }

    @Test fun chaosComboUsesOnlySelected() {
        val ids = listOf("gemini", "deepseek")
        val others = Rules.CHAOS_MARKERS.filterKeys { it !in ids }.values.flatten()
        for (seed in 0 until 10) {
            val out = Rules.ruleTransform(p("chaos"), long, Random(seed), ids)
            assertEquals(out, 2, Rules.countPersonasMarked(out, ids))
            assertTrue(out, others.filter { it != "？" }.none { it in out.replace("这事", "") })
        }
    }

    @Test fun invalidCombos() {
        assertThrows(IllegalArgumentException::class.java) { Rules.validateMixIds(listOf("gemini")) }
        assertThrows(IllegalArgumentException::class.java) { Rules.validateMixIds(listOf("gemini", "nope")) }
        assertEquals(listOf("gemini", "deepseek"), Rules.validateMixIds(listOf("gemini", "deepseek", "gemini")))
    }

    @Test fun gptDefensive() {
        val gpt = p("gpt")
        for (seed in 0 until 10) {
            val out = Rules.ruleTransform(gpt, "明天 9:30 开会，PPT 还没做😭", Random(seed))
            assertTrue(out, Rules.countHedges(out) >= 2)
            assertTrue(out, gpt.forbidden.none { it in out })
        }
        assertTrue(Rules.gptFix("我不去了。").startsWith("需要指出的是，"))
        assertEquals(3, Rules.countHedges("需要指出的是，我不去了；这并不是否定安排，而是体力未必够。"))
    }

    @Test fun geminiKeepsWords() {
        for ((src, keep) in listOf("我去超市" to "超市", "今天太阳好大" to "太阳", "真相大白了" to "真相")) {
            assertTrue(Rules.geminiFix(src).contains(keep))
        }
        assertFalse(Rules.geminiFix("说真的，").contains("，，"))
    }

    @Test fun mixTopUpThreshold() {
        val two = listOf("gemini", "deepseek")
        val ok = "今天加班到十点，本猫猫极其不想干了。这事，我认。"
        assertEquals(ok, PostProcessor.process(p("chaos"), long, ok, two).text)
        val three = listOf("grok", "doubao", "claude")
        // 用户 12-02：口癖不足不再用规则在原文前后补，改为再问一次模型
        val r = PostProcessor.process(p("chaos"), long, "今天加班到十点，不想干了，老板还在发消息，饭没吃。", three)
        assertTrue(r.toString(), r.needsRetry)
    }

    @Test fun lengthIsCodePoints() {
        val claude = p("claude")
        assertEquals(PostProcessor.lengthLimit(claude, "好".repeat(30)), PostProcessor.lengthLimit(claude, "😀".repeat(30)))
    }

    @Test fun reviewFixDetect() {
        assertFalse(ResponseDetector.isResponse("我今天来不了", "抱歉抱歉，我今天来不了啦～"))
        assertFalse(ResponseDetector.isResponse("能帮我一下吗？", "你可以帮我一下吗？"))
        assertTrue(ResponseDetector.isResponse("你吃了吗？", "我吃了哦～你呢？"))
        assertTrue(ResponseDetector.isResponse("我好累", "辛苦啦，早点休息吧～"))
    }
}
