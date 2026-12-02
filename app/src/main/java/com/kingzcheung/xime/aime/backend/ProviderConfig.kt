package com.kingzcheung.xime.aime.backend

import kotlinx.serialization.json.JsonObject
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

enum class Protocol { OPENAI, ANTHROPIC, GEMINI }

/** REMOTE：失败回退原文；REMOTE_RULES_ON_FAILURE：失败改用离线规则；RULES：只用规则；OFF：不转换。 */
enum class BackendMode { REMOTE, REMOTE_RULES_ON_FAILURE, RULES, OFF }

data class ProviderConfig(
    val id: String,
    val name: String,
    val protocol: Protocol,
    val baseUrl: String,
    val apiKey: String,
    val model: String,
    val extraBody: JsonObject? = null,
) {
    /** 永远不打印明文 Key。 */
    override fun toString(): String =
        "ProviderConfig(id=$id, name=$name, protocol=$protocol, baseUrl=$baseUrl, apiKey=${mask(apiKey)}, model=$model)"

    companion object {
        fun mask(key: String): String = if (key.length <= 4) "***" else "***" + key.takeLast(4)
    }
}

class InsecureUrlException(message: String) : IllegalArgumentException(message)

/** 只允许 HTTPS；明文 HTTP 仅限本机与局域网（如自建 Ollama）。 */
object UrlPolicy {
    private val PRIVATE_V4 = Regex("""^(10\.|127\.|192\.168\.|172\.(1[6-9]|2\d|3[01])\.)""")

    fun check(url: String) {
        val u = url.toHttpUrlOrNull() ?: throw InsecureUrlException("不是有效的 http(s) 地址")
        if (u.isHttps) return
        val h = u.host
        val lan = h == "localhost" || h == "::1" || h.endsWith(".local") || PRIVATE_V4.containsMatchIn(h)
        if (!lan) throw InsecureUrlException("必须使用 HTTPS（明文 HTTP 只允许本机或局域网地址）")
    }
}
