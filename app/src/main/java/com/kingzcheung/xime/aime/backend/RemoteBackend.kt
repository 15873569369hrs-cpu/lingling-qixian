package com.kingzcheung.xime.aime.backend

import com.kingzcheung.xime.aime.prompt.ChatMessage
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** 后端错误；message 已脱敏，可以安全显示或记录。 */
class BackendException(message: String) : Exception(message)

/** 三种协议的远程调用。所有错误信息都把 Key 替换成 ***。 */
class RemoteBackend(private val client: OkHttpClient = HttpClients.shared) {
    private val json = Json { ignoreUnknownKeys = true }
    private val jsonType = "application/json; charset=utf-8".toMediaType()

    suspend fun complete(cfg: ProviderConfig, messages: List<ChatMessage>, temperature: Double, n: Int, timeoutMs: Long): List<String> {
        val base = cfg.baseUrl.trimEnd('/')
        guard(cfg) { UrlPolicy.check(base) }
        val system = messages.filter { it.role == "system" }.joinToString("\n") { it.content }
        val turns = messages.filter { it.role != "system" }
        val (url, body) = when (cfg.protocol) {
            Protocol.OPENAI -> "$base/chat/completions" to buildJsonObject {
                put("model", cfg.model)
                put("messages", buildJsonArray { messages.forEach { add(msg(it.role, it.content)) } })
                put("temperature", temperature)
                put("stream", false)
                if (n > 1) put("n", n)
            }
            Protocol.ANTHROPIC -> "$base/v1/messages" to buildJsonObject {
                put("model", cfg.model)
                put("max_tokens", 1024)
                if (system.isNotEmpty()) put("system", system)
                put("messages", buildJsonArray { turns.forEach { add(msg(it.role, it.content)) } })
                put("temperature", temperature.coerceAtMost(1.0))
            }
            Protocol.GEMINI -> "$base/v1beta/models/${cfg.model}:generateContent" to buildJsonObject {
                if (system.isNotEmpty()) put("systemInstruction", parts(system))
                put("contents", buildJsonArray {
                    turns.forEach { t ->
                        add(buildJsonObject {
                            put("role", if (t.role == "assistant") "model" else "user")
                            put("parts", parts(t.content)["parts"]!!)
                        })
                    }
                })
                put("generationConfig", buildJsonObject {
                    put("temperature", temperature)
                    if (n > 1) put("candidateCount", n)
                })
            }
        }
        val merged = JsonObject(body + (cfg.extraBody ?: emptyMap()))
        val req = authed(cfg, Request.Builder().url(url)).post(merged.toString().toRequestBody(jsonType)).build()
        val text = call(cfg, req, timeoutMs)
        return guard(cfg) { parseCompletion(cfg.protocol, json.parseToJsonElement(text)) }
    }

    suspend fun listModels(cfg: ProviderConfig, timeoutMs: Long = 8000): List<String> {
        val base = cfg.baseUrl.trimEnd('/')
        guard(cfg) { UrlPolicy.check(base) }
        val url = when (cfg.protocol) {
            Protocol.OPENAI -> "$base/models"
            Protocol.ANTHROPIC -> "$base/v1/models"
            Protocol.GEMINI -> "$base/v1beta/models"
        }
        val text = call(cfg, authed(cfg, Request.Builder().url(url)).get().build(), timeoutMs)
        return guard(cfg) {
            val root = json.parseToJsonElement(text).jsonObject
            when (cfg.protocol) {
                Protocol.GEMINI -> root["models"]?.jsonArray.orEmpty()
                    .map { it.jsonObject["name"]!!.jsonPrimitive.content.removePrefix("models/") }
                else -> root["data"]?.jsonArray.orEmpty().map { it.jsonObject["id"]!!.jsonPrimitive.content }
            }
        }
    }

    /** 提前建好 TLS 连接，结果丢弃，任何错误都忽略。 */
    fun prewarm(cfg: ProviderConfig) {
        val base = cfg.baseUrl.trimEnd('/')
        runCatching { UrlPolicy.check(base) }.getOrElse { return }
        val req = runCatching { Request.Builder().url(base).head().build() }.getOrElse { return }
        client.newCall(req).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {}
            override fun onResponse(call: Call, response: Response) { response.close() }
        })
    }

    private fun authed(cfg: ProviderConfig, b: Request.Builder): Request.Builder = when (cfg.protocol) {
        Protocol.OPENAI -> b.header("Authorization", "Bearer ${cfg.apiKey}")
        Protocol.ANTHROPIC -> b.header("x-api-key", cfg.apiKey).header("anthropic-version", "2023-06-01")
        Protocol.GEMINI -> b.header("x-goog-api-key", cfg.apiKey)
    }

    private fun parseCompletion(p: Protocol, root: JsonElement): List<String> {
        val o = root.jsonObject
        val out = when (p) {
            Protocol.OPENAI -> o["choices"]!!.jsonArray.map { c ->
                (c.jsonObject["message"]!!.jsonObject["content"] as? JsonPrimitive)?.content.orEmpty()
            }
            Protocol.ANTHROPIC -> listOf(o["content"]!!.jsonArray
                .filter { it.jsonObject["type"]?.jsonPrimitive?.content == "text" }
                .joinToString("") { it.jsonObject["text"]!!.jsonPrimitive.content })
            Protocol.GEMINI -> o["candidates"]!!.jsonArray.map { c ->
                c.jsonObject["content"]?.jsonObject?.get("parts")?.jsonArray.orEmpty()
                    .joinToString("") { it.jsonObject["text"]?.jsonPrimitive?.content.orEmpty() }
            }
        }
        if (out.isEmpty()) throw IllegalStateException("响应里没有候选")
        return out
    }

    private suspend fun call(cfg: ProviderConfig, req: Request, timeoutMs: Long): String {
        val c = client.newBuilder().callTimeout(timeoutMs, TimeUnit.MILLISECONDS).build().newCall(req)
        val resp = try {
            suspendCancellableCoroutine<Response> { cont ->
                cont.invokeOnCancellation { c.cancel() }
                c.enqueue(object : Callback {
                    override fun onFailure(call: Call, e: IOException) { cont.resumeWithException(e) }
                    override fun onResponse(call: Call, response: Response) { cont.resume(response) }
                })
            }
        } catch (e: IOException) {
            throw BackendException(redact(cfg, "${e.javaClass.simpleName}: ${e.message}"))
        }
        resp.use {
            val text = try { it.body.string() } catch (e: IOException) {
                throw BackendException(redact(cfg, "${e.javaClass.simpleName}: ${e.message}"))
            }
            if (!it.isSuccessful) throw BackendException(redact(cfg, "HTTP ${it.code}: ${text.take(200)}"))
            return text
        }
    }

    private inline fun <T> guard(cfg: ProviderConfig, block: () -> T): T = try { block() } catch (e: BackendException) {
        throw e
    } catch (e: InsecureUrlException) {
        throw BackendException(e.message.orEmpty())
    } catch (e: Exception) {
        throw BackendException(redact(cfg, "${e.javaClass.simpleName}: ${e.message}"))
    }

    private fun redact(cfg: ProviderConfig, s: String) = if (cfg.apiKey.isEmpty()) s else s.replace(cfg.apiKey, "***")

    private fun msg(role: String, content: String) = buildJsonObject { put("role", role); put("content", content) }
    private fun parts(text: String) = buildJsonObject {
        put("parts", JsonArray(listOf(buildJsonObject { put("text", text) })))
    }
}
