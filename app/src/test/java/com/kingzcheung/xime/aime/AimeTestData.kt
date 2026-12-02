package com.kingzcheung.xime.aime

import com.kingzcheung.xime.aime.persona.PersonaRepository
import com.kingzcheung.xime.aime.persona.PersonaSource
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import java.io.File

/** 单测共用：从 assets 目录读人格，从 test resources 读 Python 导出的用例。 */
object AimeTestData {
    private val personaDir = File("src/main/assets/aime/personas")

    val assetsSource: PersonaSource by lazy {
        PersonaSource("assets") {
            personaDir.listFiles().orEmpty().filter { File(it, "persona.json").isFile }
                .associate { "${it.name}/persona.json" to File(it, "persona.json").readText() }
        }
    }

    val repo: PersonaRepository by lazy { PersonaRepository(listOf(assetsSource)) }

    fun resource(path: String): JsonElement {
        val text = AimeTestData::class.java.classLoader!!.getResource("aime/$path")!!.readText()
        return Json.parseToJsonElement(text)
    }
}
