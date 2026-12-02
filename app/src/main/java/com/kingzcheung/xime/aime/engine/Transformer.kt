package com.kingzcheung.xime.aime.engine

import com.kingzcheung.xime.aime.backend.BackendException
import com.kingzcheung.xime.aime.backend.BackendMode
import com.kingzcheung.xime.aime.backend.ProviderConfig
import com.kingzcheung.xime.aime.backend.RemoteBackend
import com.kingzcheung.xime.aime.persona.PersonaRepository
import com.kingzcheung.xime.aime.persona.PersonaSpec
import com.kingzcheung.xime.aime.post.PostProcessor
import com.kingzcheung.xime.aime.post.ResponseDetector
import com.kingzcheung.xime.aime.prompt.ChatMessage
import com.kingzcheung.xime.aime.prompt.PromptBuilder
import com.kingzcheung.xime.aime.rules.Rules
import com.kingzcheung.xime.aime.util.cpLen
import kotlin.random.Random

data class TransformRequest(
    val personaId: String,
    val mixIds: List<String>?,
    val text: String,
    val variants: Int = 1,
    val manual: Boolean = false,
)

data class TransformResult(
    val request: TransformRequest,
    val candidates: List<String>,
    val latencyMs: Long,
    val retried: Boolean,
    val fellBack: Boolean,
    val error: String?,
)

/** Python backend._one 的移植：请求 → 清洗 → 回应检测 → 后处理 → 重试一次 → 回退。 */
class Transformer(
    private val repo: PersonaRepository,
    private val backend: RemoteBackend,
    private val providerFor: () -> ProviderConfig?,
    private val mode: () -> BackendMode,
    private val timeoutMs: () -> Long = { 5000 },
) {
    suspend fun run(req: TransformRequest): TransformResult {
        val start = System.nanoTime()
        fun ms() = (System.nanoTime() - start) / 1_000_000
        fun fallback(error: String?) = TransformResult(req, listOf(req.text), ms(), retried = true, fellBack = true, error = error)

        val persona = repo.get(req.personaId) ?: return fallback("未知人格：${req.personaId}")
        val m = mode()
        if (m == BackendMode.OFF) return fallback("已关闭")
        if (m == BackendMode.RULES) return rules(persona, req, ms(), retried = false, error = null)

        val cfg = providerFor()
        var error: String? = if (cfg == null) "未配置服务商" else null
        if (cfg != null) {
            val base = try {
                PromptBuilder.build(persona, req.text, req.variants, req.mixIds) { id -> repo.get(id) ?: error("未知人格：$id") }
            } catch (e: IllegalArgumentException) { return fallback(e.message) } catch (e: IllegalStateException) { return fallback(e.message) }
            var messages = base
            var soft: String? = null  // 照抄 / 太长 / 混合口癖不足：先重试，最后仍用模型输出，不退回规则（规则本身就是在原文外套话）
            for (attempt in 0 until MAX_ATTEMPTS) {
                val outs = try {
                    backend.complete(cfg, messages, if (req.variants > 1) 0.9 else 0.8, req.variants, timeoutMs())
                } catch (e: BackendException) { error = e.message; continue }
                val good = LinkedHashSet<String>()
                for (raw in outs) for (cand in PostProcessor.clean(raw)) {
                    if (ResponseDetector.isResponse(req.text, cand)) { error = "response-style output"; continue }
                    val pr = PostProcessor.process(persona, req.text, cand, req.mixIds)
                    if (pr.needsRetry) {
                        error = pr.reason
                        if (pr.reason in PostProcessor.SOFT_REASONS) soft = pr.text
                        // 重试时明确告诉模型哪里不对，否则它会再照抄一次（对应 backend.py）
                        if (pr.reason == "copied") messages = base + ChatMessage("assistant", raw) + ChatMessage("user", PromptBuilder.RETRY_COPIED)
                        continue
                    }
                    good += pr.text
                    if (good.size >= req.variants) break
                }
                if (good.isNotEmpty()) return TransformResult(req, good.toList(), ms(), retried = attempt > 0, fellBack = false, error = null)
            }
            soft?.let { return TransformResult(req, listOf(it), ms(), retried = true, fellBack = false, error = null) }
        }
        return if (m == BackendMode.REMOTE_RULES_ON_FAILURE) rules(persona, req, ms(), retried = true, error = error) else fallback(error)
    }

    private fun rules(p: PersonaSpec, req: TransformRequest, ms: Long, retried: Boolean, error: String?): TransformResult = try {
        val out = Rules.ruleTransform(p, req.text, Random(req.text.cpLen), req.mixIds)
        TransformResult(req, listOf(out), ms, retried, fellBack = false, error = error)
    } catch (e: IllegalArgumentException) {
        TransformResult(req, listOf(req.text), ms, retried, fellBack = true, error = e.message)
    }

    companion object { const val MAX_ATTEMPTS = 2 }
}
