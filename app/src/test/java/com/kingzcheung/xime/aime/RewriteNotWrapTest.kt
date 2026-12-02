package com.kingzcheung.xime.aime

import com.kingzcheung.xime.aime.backend.BackendMode
import com.kingzcheung.xime.aime.backend.Protocol
import com.kingzcheung.xime.aime.backend.ProviderConfig
import com.kingzcheung.xime.aime.backend.RemoteBackend
import com.kingzcheung.xime.aime.engine.TransformRequest
import com.kingzcheung.xime.aime.engine.Transformer
import com.kingzcheung.xime.aime.post.PostProcessor
import com.kingzcheung.xime.aime.prompt.PromptBuilder
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** 用户 12-02：改写不能只是"固定开头 + 原文照抄 + 口癖结尾"。对应 Python tests/test_rewrite_not_wrap.py。 */
class RewriteNotWrapTest {
    private val repo = AimeTestData.repo
    private lateinit var server: MockWebServer
    private val backend = RemoteBackend(OkHttpClient())

    @Before fun setUp() { server = MockWebServer(); server.start() }
    @After fun tearDown() { server.close() }

    private fun cfg() = ProviderConfig("p", "test", Protocol.OPENAI, server.url("/").toString().trimEnd('/'), "sk-test", "m", null)
    private fun openai(content: String) = MockResponse.Builder()
        .body("""{"choices":[{"message":{"content":${Json.encodeToString(JsonPrimitive(content))}}}]}""").build()
    private fun run(text: String, pid: String = "claude") = runBlocking {
        Transformer(repo, backend, providerFor = { cfg() }, mode = { BackendMode.REMOTE_RULES_ON_FAILURE })
            .run(TransformRequest(pid, null, text, 1, manual = true))
    }

    @Test fun wrappedCopyIsDetected() {
        assertTrue(PostProcessor.copiesSource("这个方案我觉得不太行", "说真的，这个方案我觉得不太行，也许咱们可以再看看别的思路。"))
        assertTrue(PostProcessor.copiesSource("这个方案我觉得不太行", "这个方案本猫猫觉得极其不太行！"))
        assertFalse(PostProcessor.copiesSource("这个方案我觉得不太行", "说真的，这方案我看着还差点火候，咱们再琢磨琢磨。"))
        assertFalse(PostProcessor.copiesSource("好的。", "好的，我明白了。"))
    }

    @Test fun noForcedOpenersOrJiqi() {
        val g = "我今天大概率不出门了，这并不是在回避谁。"
        assertEquals(g, PostProcessor.process(repo.get("gpt")!!, "我今天不想出门", g).text)
        val m = "这家店的面好吃到本猫猫原地打滚！"
        assertEquals(m, PostProcessor.process(repo.get("gemini")!!, "这家店的面很好吃", m).text)
    }

    @Test fun weakMixRetriesInsteadOfRuleWrapping() {
        val r = PostProcessor.process(repo.get("chaos")!!, "今天加班到十点，真的不想干了。", "今天加班很久，真的累。", listOf("claude", "gpt", "gemini"))
        assertTrue(r.needsRetry); assertEquals("mix_weak", r.reason)
    }

    @Test fun promptDemandsRealRewrite() {
        val system = PromptBuilder.build(repo.get("claude")!!, "这个方案我觉得不太行", 1, null) { repo.get(it)!! }[0].content
        assertTrue("不要原样照搬" in system); assertTrue("同一个开头" in system)
    }

    @Test fun retryAfterCopyTellsModelWhatWasWrong() {
        val copy = "说真的，这个方案我觉得不太行，也许咱们可以再看看别的思路。"
        val good = "这方案我看着还差点火候，咱们再琢磨琢磨。"
        server.enqueue(openai(copy)); server.enqueue(openai(good))
        val r = run("这个方案我觉得不太行")
        assertEquals(listOf(good), r.candidates); assertFalse(r.fellBack)
        server.takeRequest()
        val msgs = Json.parseToJsonElement(server.takeRequest().body!!.utf8()).jsonObject["messages"]!!.jsonArray
        val last = msgs[msgs.size - 1].jsonObject; val prev = msgs[msgs.size - 2].jsonObject
        assertEquals("assistant", prev["role"]!!.jsonPrimitive.content); assertEquals(copy, prev["content"]!!.jsonPrimitive.content)
        assertEquals("user", last["role"]!!.jsonPrimitive.content); assertTrue("照抄" in last["content"]!!.jsonPrimitive.content)
    }

    @Test fun copyTwiceKeepsModelOutputNotRuleWrapper() {
        val c2 = "确实，这个方案我觉得不太行，我在想要不要换一个。"
        server.enqueue(openai("说真的，这个方案我觉得不太行，也许咱们可以再看看别的思路。")); server.enqueue(openai(c2))
        val r = run("这个方案我觉得不太行")
        assertEquals(listOf(c2), r.candidates); assertFalse(r.fellBack)
    }

    @Test fun tooLongTwiceKeepsTrimmedOutput() {
        val long = "今天真的是被工作彻底榨干了，说真的，整个人都有点撑不住，我在想是不是该好好休息一下，再这样下去身体会吃不消的。"
        server.enqueue(openai(long)); server.enqueue(openai(long))
        val r = run("好累")
        assertFalse(r.fellBack)
        assertTrue(r.candidates[0] != "好累" && r.candidates[0].last() in "。！？…")
    }
}
