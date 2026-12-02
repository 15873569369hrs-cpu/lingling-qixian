package com.kingzcheung.xime.aime.persona

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** 人格包（assets/aime/personas/<id>/persona.json），字段与 tools/aime_py/persona.py 一致。 */
data class PersonaSpec(
    val id: String,
    val displayName: String,
    val order: Int,
    val isMix: Boolean,
    val themeId: String,
    val styleDescription: String,
    val seedSamples: List<Pair<String, String>>,
    val samples: List<Pair<String, String>>,
    val negativeExample: Pair<String, String>,
    val mustInclude: List<String>,
    val forbidden: List<String>,
    val maxLengthRatio: Double,
    val provider: String,
    val model: String,
)

class PersonaParseException(message: String) : IllegalArgumentException(message)

object PersonaParser {
    /** 字段顺序与 Python dataclass 一致：缺字段时报告第一个缺的。 */
    private val FIELDS = listOf("id", "displayName", "order", "isMix", "themeId", "styleDescription", "seedSamples",
        "samples", "negativeExample", "mustInclude", "forbidden", "maxLengthRatio", "provider", "model")

    fun parse(json: String, source: String): PersonaSpec {
        val o: JsonObject = try {
            Json.parseToJsonElement(json).jsonObject
        } catch (e: Exception) {
            throw PersonaParseException("$source: invalid json")
        }
        FIELDS.firstOrNull { it !in o }?.let { throw PersonaParseException("$source: missing field '$it'") }
        fun str(k: String) = o[k]!!.jsonPrimitive.content
        fun strs(k: String) = o[k]!!.jsonArray.map { it.jsonPrimitive.content }
        fun pairs(k: String) = o[k]!!.jsonArray.map { pair(it, source, k) }
        return try {
            PersonaSpec(
                id = str("id"), displayName = str("displayName"), order = o["order"]!!.jsonPrimitive.int,
                isMix = o["isMix"]!!.jsonPrimitive.boolean, themeId = str("themeId"),
                styleDescription = str("styleDescription"), seedSamples = pairs("seedSamples"), samples = pairs("samples"),
                negativeExample = pair(o["negativeExample"]!!, source, "negativeExample"),
                mustInclude = strs("mustInclude"), forbidden = strs("forbidden"),
                maxLengthRatio = o["maxLengthRatio"]!!.jsonPrimitive.double,
                provider = str("provider"), model = str("model"),
            )
        } catch (e: PersonaParseException) {
            throw e
        } catch (e: Exception) {
            throw PersonaParseException("$source: bad field value (${e.message})")
        }
    }

    private fun pair(e: JsonElement, source: String, field: String): Pair<String, String> {
        val a = e.jsonArray
        if (a.size != 2) throw PersonaParseException("$source: '$field' entries must be [src, out]")
        return a[0].jsonPrimitive.content to a[1].jsonPrimitive.content
    }
}
