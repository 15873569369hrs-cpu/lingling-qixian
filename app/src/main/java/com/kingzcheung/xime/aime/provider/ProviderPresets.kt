package com.kingzcheung.xime.aime.provider

import com.kingzcheung.xime.aime.backend.Protocol
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/** 卡片配色/装饰的"血缘"。 */
enum class Lineage { ANTHROPIC, OPENAI, GOOGLE, DEEPSEEK, XAI, SEED, MIXED }

data class ProviderPreset(
    val id: String,
    val name: String,
    val protocol: Protocol,
    val baseUrl: String,
    val recommendedModel: String,
    val reason: String,
    val applyUrl: String,
    val lineage: Lineage,
    val recommendFor: List<String>,
    val avatarAsset: String?,
    val extraBody: JsonObject? = null,
)

/**
 * 推荐清单（2026-12-02 联网核实，见本仓库 docs/provider-presets.md）。
 * 推荐模型只是默认值：添加后 App 会拉取该服务商的模型列表供用户选择。
 * 排序依据 Phase 0 实测：DeepSeek flash（关闭思考）98% 成功、中位 2.2s，排第一。
 */
object ProviderPresets {
    private val noThinking = buildJsonObject { putJsonObject("thinking") { put("type", "disabled") } }

    val all: List<ProviderPreset> = listOf(
        ProviderPreset("deepseek", "DeepSeek", Protocol.OPENAI, "https://api.deepseek.com", "deepseek-flash",
            "实测最稳：快、便宜、中文好", "https://platform.deepseek.com/api_keys", Lineage.DEEPSEEK,
            listOf("deepseek", "通用默认"), null, noThinking),
        ProviderPreset("volcengine", "火山方舟（豆包）", Protocol.OPENAI, "https://ark.cn-beijing.volces.com/api/v3", "doubao-seed-2.0-pro",
            "豆包本家，撒娇腔最自然", "https://console.volcengine.com/ark", Lineage.SEED,
            listOf("doubao"), "aime/providers/seed.webp", noThinking),
        ProviderPreset("siliconflow", "硅基流动", Protocol.OPENAI, "https://api.siliconflow.cn/v1", "deepseek-ai/DeepSeek-V4.1-Flash",
            "一个 Key 用多家开源模型", "https://cloud.siliconflow.cn/account/ak", Lineage.MIXED,
            listOf("通用"), null),
        ProviderPreset("bailian", "阿里云百炼", Protocol.OPENAI, "https://dashscope.aliyuncs.com/compatible-mode/v1", "qwen3.6-flash",
            "千问 flash，便宜量大", "https://bailian.console.aliyun.com/", Lineage.MIXED,
            listOf("通用"), "aime/providers/qwen.webp"),
        ProviderPreset("zhipu", "智谱", Protocol.OPENAI, "https://open.bigmodel.cn/api/paas/v4", "glm-5.3",
            "中文语感好", "https://open.bigmodel.cn/usercenter/apikeys", Lineage.MIXED,
            listOf("通用"), "aime/providers/glm.webp"),
        ProviderPreset("moonshot", "Moonshot / Kimi", Protocol.OPENAI, "https://api.moonshot.cn/v1", "kimi-k3",
            "长文和口语都稳", "https://platform.moonshot.cn/console/api-keys", Lineage.MIXED,
            listOf("通用"), "aime/providers/kimi.webp"),
        ProviderPreset("hunyuan", "腾讯混元", Protocol.OPENAI, "https://tokenhub.tencentmaas.com/v1", "hy3",
            "腾讯系，国内直连", "https://cloud.tencent.com/product/hunyuan", Lineage.MIXED,
            listOf("通用"), "aime/providers/hunyuan.webp"),
        ProviderPreset("minimax", "MiniMax", Protocol.OPENAI, "https://api.minimaxi.com/v1", "MiniMax-M2.7",
            "语气生动，适合撒娇和夸张", "https://platform.minimaxi.com/user-center/basic-information/interface-key", Lineage.MIXED,
            listOf("doubao", "gemini"), null),
        ProviderPreset("openai", "OpenAI", Protocol.OPENAI, "https://api.openai.com/v1", "gpt-5.4-mini",
            "防御龙本家", "https://platform.openai.com/api-keys", Lineage.OPENAI,
            listOf("gpt"), null),
        ProviderPreset("anthropic", "Anthropic", Protocol.ANTHROPIC, "https://api.anthropic.com", "claude-haiku-5-5",
            "Claude 本家，温柔体贴", "https://console.anthropic.com/settings/keys", Lineage.ANTHROPIC,
            listOf("claude"), null),
        ProviderPreset("google", "Google AI Studio", Protocol.GEMINI, "https://generativelanguage.googleapis.com", "gemini-3.5-flash-lite",
            "极其猫本家，有免费额度", "https://aistudio.google.com/apikey", Lineage.GOOGLE,
            listOf("gemini"), null),
        ProviderPreset("xai", "xAI", Protocol.OPENAI, "https://api.x.ai/v1", "grok-4-1-fast-non-reasoning",
            "Grok 本家，阴阳怪气", "https://console.x.ai", Lineage.XAI,
            listOf("grok"), null),
        ProviderPreset("openrouter", "OpenRouter", Protocol.OPENAI, "https://openrouter.ai/api/v1", "deepseek/deepseek-v4.1-flash",
            "聚合平台，一个 Key 用遍各家", "https://openrouter.ai/keys", Lineage.MIXED,
            listOf("通用"), null),
        ProviderPreset("ollama", "Ollama（本地）", Protocol.OPENAI, "http://localhost:11434/v1", "qwen3.5:4b",
            "离线跑在自己电脑上，局域网可用", "https://ollama.com/download", Lineage.MIXED,
            listOf("通用"), null),
    )
}
