package com.kingzcheung.xime.aime.provider

import com.kingzcheung.xime.aime.backend.Protocol
import com.kingzcheung.xime.aime.backend.ProviderConfig
import com.kingzcheung.xime.aime.prefs.KeyValueStore
import com.kingzcheung.xime.plugin.ValueCipher
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/** 服务商列表。API Key 只以密文落盘；list() 返回解密后的配置给调用方。 */
class ProviderStore(private val store: KeyValueStore, private val cipher: ValueCipher) {

    fun list(): List<ProviderConfig> = raw().mapNotNull { o ->
        runCatching {
            ProviderConfig(
                id = o.s("id"), name = o.s("name"), protocol = Protocol.valueOf(o.s("protocol")),
                baseUrl = o.s("baseUrl"), apiKey = cipher.decrypt(o.s("key")).orEmpty(), model = o.s("model"),
                extraBody = o["extra"] as? JsonObject,
            )
        }.getOrNull()
    }

    fun upsert(cfg: ProviderConfig) {
        val entry = buildJsonObject {
            put("id", cfg.id); put("name", cfg.name); put("protocol", cfg.protocol.name)
            put("baseUrl", cfg.baseUrl); put("key", cipher.encrypt(cfg.apiKey)); put("model", cfg.model)
            cfg.extraBody?.let { put("extra", it) }
        }
        val list = raw().toMutableList()
        val i = list.indexOfFirst { it["id"]?.jsonPrimitive?.content == cfg.id }
        if (i >= 0) list[i] = entry else list += entry
        save(list)
    }

    fun remove(id: String) {
        save(raw().filter { it["id"]?.jsonPrimitive?.content != id })
        if (defaultId == id) store.remove(DEFAULT)
    }

    fun get(id: String): ProviderConfig? = list().firstOrNull { it.id == id }

    var defaultId: String?
        get() = store.getString(DEFAULT)
        set(v) { if (v == null) store.remove(DEFAULT) else store.putString(DEFAULT, v) }

    /** 指定的默认项；不存在时回退第一项。 */
    val default: ProviderConfig?
        get() = list().let { all -> all.firstOrNull { it.id == defaultId } ?: all.firstOrNull() }

    private fun raw(): List<JsonObject> = store.getString(KEY)?.let { s ->
        runCatching { Json.parseToJsonElement(s).jsonArray.map { it.jsonObject } }.getOrNull()
    }.orEmpty()

    private fun save(list: List<JsonObject>) = store.putString(KEY, JsonArray(list).toString())
    private fun JsonObject.s(k: String) = getValue(k).jsonPrimitive.content

    companion object {
        private const val KEY = "aime_providers"
        private const val DEFAULT = "aime_provider_default"
    }
}
