package com.kingzcheung.xime.aime

import com.kingzcheung.xime.aime.backend.BackendMode
import com.kingzcheung.xime.aime.backend.InsecureUrlException
import com.kingzcheung.xime.aime.backend.Protocol
import com.kingzcheung.xime.aime.backend.ProviderConfig
import com.kingzcheung.xime.aime.backend.RemoteBackend
import com.kingzcheung.xime.aime.backend.UrlPolicy
import com.kingzcheung.xime.aime.engine.TransformRequest
import com.kingzcheung.xime.aime.engine.Transformer
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.SocketEffect
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit

class RemoteBackendTest {
    private val key = "sk-test-SECRET-123"
    private lateinit var server: MockWebServer
    private val backend = RemoteBackend(OkHttpClient())

    @Before fun setUp() { server = MockWebServer(); server.start() }
    @After fun tearDown() { server.close() }

    private fun cfg(protocol: Protocol = Protocol.OPENAI, extra: kotlinx.serialization.json.JsonObject? = null) =
        ProviderConfig("p", "test", protocol, server.url("/").toString().trimEnd('/'), key, "m", extra)

    private fun openai(content: String) = MockResponse.Builder()
        .body("""{"choices":[{"message":{"content":${Json.encodeToString(kotlinx.serialization.json.JsonPrimitive(content))}}}]}""").build()

    private fun transformer(mode: BackendMode = BackendMode.REMOTE) =
        Transformer(AimeTestData.repo, backend, providerFor = { cfg() }, mode = { mode })

    private fun run(t: Transformer, pid: String = "claude", text: String = "今天加班到十点，真的不想干了。",
                    mix: List<String>? = null) = runBlocking { t.run(TransformRequest(pid, mix, text, 1, manual = true)) }

    @Test fun successReturnsPostProcessed() {
        server.enqueue(openai("今天加班到十点，说真的，我不想干了。"))
        val r = run(transformer())
        assertEquals(listOf("今天加班到十点，说真的，我不想干了。"), r.candidates)
        assertFalse(r.fellBack); assertFalse(r.retried)
        val req = server.takeRequest()
        assertEquals("/chat/completions", req.url.encodedPath)
        assertEquals("Bearer $key", req.headers["Authorization"])
    }

    @Test fun responseStyleRetriesThenFallsBack() {
        server.enqueue(openai("我理解你今天的疲惫。")); server.enqueue(openai("我理解你今天的疲惫。"))
        val r = run(transformer())
        assertTrue(r.fellBack); assertEquals(listOf("今天加班到十点，真的不想干了。"), r.candidates)
    }

    @Test fun responseThenGood() {
        server.enqueue(openai("我理解你今天的疲惫。")); server.enqueue(openai("说真的，今天加班到十点，我不想干了。"))
        val r = run(transformer())
        assertTrue(r.retried); assertFalse(r.fellBack)
    }

    @Test fun timeoutRetriesThenFallsBack() {
        repeat(2) { server.enqueue(MockResponse.Builder().headersDelay(3, TimeUnit.SECONDS).body("{}").build()) }
        val t = Transformer(AimeTestData.repo, backend, providerFor = { cfg() }, mode = { BackendMode.REMOTE }, timeoutMs = { 300 })
        val r = run(t)
        assertTrue(r.fellBack)
    }

    @Test fun rulesOnFailureUsesRuleBackend() {
        server.enqueue(MockResponse.Builder().code(500).build()); server.enqueue(MockResponse.Builder().code(500).build())
        val r = run(transformer(BackendMode.REMOTE_RULES_ON_FAILURE), pid = "gemini", text = "今天很累。")
        assertFalse(r.fellBack)
        assertTrue(r.candidates[0], "极其" in r.candidates[0] && "本猫猫" in r.candidates[0])
    }

    @Test fun extraBodyPassedThrough() {
        server.enqueue(openai("行。"))
        val extra = buildJsonObject { putJsonObject("thinking") { put("type", "disabled") } }
        val t = Transformer(AimeTestData.repo, backend, providerFor = { cfg(extra = extra) }, mode = { BackendMode.REMOTE })
        run(t, text = "好")
        val body = Json.parseToJsonElement(server.takeRequest().body!!.utf8()).jsonObject
        assertEquals("disabled", body["thinking"]!!.jsonObject["type"]!!.jsonPrimitive.content)
    }

    @Test fun mixIdsReachPromptAndPost() {
        server.enqueue(openai("今天加班到十点，不想干了。"))  // 口癖不足 → 重试
        server.enqueue(openai("十点才下班，本猫猫极其想撂挑子。这事，不干了。"))
        val r = run(transformer(), pid = "chaos", mix = listOf("gemini", "deepseek"))
        val sys = Json.parseToJsonElement(server.takeRequest().body!!.utf8()).jsonObject["messages"]!!.jsonArray[0]
            .jsonObject["content"]!!.jsonPrimitive.content
        assertTrue("2 种风格" in sys && "防御龙" !in sys)
        assertEquals(r.candidates[0], 2, com.kingzcheung.xime.aime.rules.Rules.countPersonasMarked(r.candidates[0], listOf("gemini", "deepseek")))
    }

    @Test fun anthropicFormat() {
        server.enqueue(MockResponse.Builder().body("""{"content":[{"type":"text","text":"说真的，我累了。"}]}""").build())
        val out = runBlocking { backend.complete(cfg(Protocol.ANTHROPIC), listOf(
            com.kingzcheung.xime.aime.prompt.ChatMessage("system", "SYS"), com.kingzcheung.xime.aime.prompt.ChatMessage("user", "原句：x")), 0.8, 1, 5000) }
        assertEquals(listOf("说真的，我累了。"), out)
        val req = server.takeRequest()
        assertEquals("/v1/messages", req.url.encodedPath)
        assertEquals(key, req.headers["x-api-key"]); assertTrue(req.headers["anthropic-version"] != null)
        val body = Json.parseToJsonElement(req.body!!.utf8()).jsonObject
        assertEquals("SYS", body["system"]!!.jsonPrimitive.content)
        assertEquals(1, body["messages"]!!.jsonArray.size)
    }

    @Test fun geminiFormatKeyInHeaderNotUrl() {
        server.enqueue(MockResponse.Builder().body("""{"candidates":[{"content":{"parts":[{"text":"本猫猫极其累！"}]}}]}""").build())
        val out = runBlocking { backend.complete(cfg(Protocol.GEMINI), listOf(
            com.kingzcheung.xime.aime.prompt.ChatMessage("system", "SYS"), com.kingzcheung.xime.aime.prompt.ChatMessage("user", "原句：x")), 0.8, 1, 5000) }
        assertEquals(listOf("本猫猫极其累！"), out)
        val req = server.takeRequest()
        assertEquals("/v1beta/models/m:generateContent", req.url.encodedPath)
        assertEquals(key, req.headers["x-goog-api-key"])
        assertFalse(key in req.url.toString())
    }

    @Test fun listModelsAllProtocols() {
        server.enqueue(MockResponse.Builder().body("""{"data":[{"id":"deepseek-flash"},{"id":"deepseek-v4-pro"}]}""").build())
        assertEquals(listOf("deepseek-flash", "deepseek-v4-pro"), runBlocking { backend.listModels(cfg()) })
        assertEquals("/models", server.takeRequest().url.encodedPath)
        server.enqueue(MockResponse.Builder().body("""{"data":[{"id":"claude-x"}]}""").build())
        assertEquals(listOf("claude-x"), runBlocking { backend.listModels(cfg(Protocol.ANTHROPIC)) })
        assertEquals("/v1/models", server.takeRequest().url.encodedPath)
        server.enqueue(MockResponse.Builder().body("""{"models":[{"name":"models/gemini-x"}]}""").build())
        assertEquals(listOf("gemini-x"), runBlocking { backend.listModels(cfg(Protocol.GEMINI)) })
        assertEquals("/v1beta/models", server.takeRequest().url.encodedPath)
    }

    /** Review Focus 3：三种协议出错时，错误信息里都不能有 Key。 */
    @Test fun errorNeverContainsKey() {
        for (proto in Protocol.entries) {
            server.enqueue(MockResponse.Builder().code(401).body("""{"error":"bad key $key"}""").build())
            server.enqueue(MockResponse.Builder().onResponseStart(SocketEffect.ShutdownConnection).build())
            val t = Transformer(AimeTestData.repo, backend, providerFor = { cfg(proto) }, mode = { BackendMode.REMOTE })
            val r = run(t)
            assertTrue(r.fellBack)
            assertFalse("$proto: ${r.error}", r.error.orEmpty().contains(key))
            assertFalse(cfg(proto).toString().contains(key))
        }
    }

    @Test fun httpRejectedExceptLan() {
        assertThrows(InsecureUrlException::class.java) { UrlPolicy.check("http://api.deepseek.com/v1") }
        UrlPolicy.check("http://192.168.1.5:11434/v1"); UrlPolicy.check("http://localhost:11434/v1")
        UrlPolicy.check("https://api.deepseek.com")
        assertThrows(InsecureUrlException::class.java) { UrlPolicy.check("ftp://x") }
    }

    @Test fun noProviderFallsBackWithoutNetwork() {
        val t = Transformer(AimeTestData.repo, backend, providerFor = { null }, mode = { BackendMode.REMOTE })
        val r = run(t)
        assertTrue(r.fellBack); assertNull(server.takeRequest(100, TimeUnit.MILLISECONDS))
    }
}
