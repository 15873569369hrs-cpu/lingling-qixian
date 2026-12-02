package com.kingzcheung.xime.aime.prefs

import android.content.Context
import com.kingzcheung.xime.aime.backend.BackendMode
import com.kingzcheung.xime.aime.rules.Rules
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

@Serializable
data class SavedCombo(val name: String, val ids: List<String>)

/** 七嘴八舌的全部偏好，键名统一 aime_ 前缀。读坏数据一律回退默认值。 */
class AimePrefs(private val store: KeyValueStore) {
    private val json = Json { ignoreUnknownKeys = true }

    private fun str(k: String) = store.getString(k)
    private fun bool(k: String, def: Boolean) = str(k)?.toBooleanStrictOrNull() ?: def
    private fun long(k: String, def: Long) = str(k)?.toLongOrNull() ?: def

    var currentPersona: String
        get() = str("aime_persona") ?: "deepseek"
        set(v) = store.putString("aime_persona", v)

    var mixIds: List<String>
        get() = str("aime_mix_ids")?.let { raw ->
            runCatching { Rules.validateMixIds(raw.split(',').filter { it.isNotBlank() }) }.getOrNull()
        } ?: Rules.validateMixIds(null)
        set(v) = store.putString("aime_mix_ids", Rules.validateMixIds(v).joinToString(","))

    val savedCombos: List<SavedCombo>
        get() = str("aime_combos")?.let { runCatching { json.decodeFromString(ListSerializer(SavedCombo.serializer()), it) }.getOrNull() }
            .orEmpty()

    fun saveCombo(c: SavedCombo) {
        val ids = Rules.validateMixIds(c.ids)
        val list = (savedCombos.filter { it.name != c.name } + c.copy(ids = ids)).takeLast(MAX_COMBOS)
        store.putString("aime_combos", json.encodeToString(ListSerializer(SavedCombo.serializer()), list))
    }

    fun removeCombo(name: String) {
        store.putString("aime_combos", json.encodeToString(ListSerializer(SavedCombo.serializer()), savedCombos.filter { it.name != name }))
    }

    var autoConvert: Boolean
        get() = bool("aime_auto", false)
        set(v) = store.putString("aime_auto", v.toString())

    var autoConsentShown: Boolean
        get() = bool("aime_auto_consent", false)
        set(v) = store.putString("aime_auto_consent", v.toString())

    var debounceMs: Long
        get() = long("aime_debounce", 800).coerceIn(500, 2000)
        set(v) = store.putString("aime_debounce", v.coerceIn(500, 2000).toString())

    var candidateCount: Int
        get() = long("aime_candidates", 1).toInt().coerceIn(1, 3)
        set(v) = store.putString("aime_candidates", v.coerceIn(1, 3).toString())

    var blockedPackages: Set<String>
        get() = str("aime_blocked")?.split('\n')?.filter { it.isNotBlank() }?.toSet().orEmpty()
        set(v) = store.putString("aime_blocked", v.joinToString("\n"))

    var linkSkin: Boolean
        get() = bool("aime_link_skin", true)
        set(v) = store.putString("aime_link_skin", v.toString())

    var barVisible: Boolean
        get() = bool("aime_bar_visible", true)
        set(v) = store.putString("aime_bar_visible", v.toString())

    /** 转换完成后直接用第一个候选替换原文（可在转换条上撤销）。 */
    var autoReplace: Boolean
        get() = bool("aime_auto_replace", false)
        set(v) = store.putString("aime_auto_replace", v.toString())

    /** 立绘皮肤的光效（按键彩虹键缝光、按下光晕）；关掉只剩静态玻璃。 */
    var artEffects: Boolean
        get() = bool("aime_art_effects", true)
        set(v) = store.putString("aime_art_effects", v.toString())

    /** 升级后第一次启动：已在用 AI 娘皮肤的人也套用一次立绘皮肤预设。 */
    var artPresetApplied: Boolean
        get() = bool("aime_art_preset_v1", false)
        set(v) = store.putString("aime_art_preset_v1", v.toString())

    var backendMode: BackendMode
        get() = str("aime_backend")?.let { runCatching { BackendMode.valueOf(it) }.getOrNull() } ?: BackendMode.REMOTE
        set(v) = store.putString("aime_backend", v.name)

    private val bindingSer = MapSerializer(String.serializer(), ListSerializer(String.serializer()))

    /** personaId → (providerId, model)；没绑定的人格跟随全局默认。 */
    var personaBinding: Map<String, Pair<String, String>>
        get() = str("aime_binding")?.let { raw ->
            runCatching { json.decodeFromString(bindingSer, raw) }.getOrNull()
                ?.filterValues { it.size == 2 }?.mapValues { (_, v) -> v[0] to v[1] }
        }.orEmpty()
        set(v) = store.putString("aime_binding", json.encodeToString(bindingSer, v.mapValues { (_, p) -> listOf(p.first, p.second) }))

    companion object {
        const val MAX_COMBOS = 3
        fun of(context: Context) = AimePrefs(SharedPrefsStore(context.getSharedPreferences("aime_prefs", Context.MODE_PRIVATE)))
    }
}
