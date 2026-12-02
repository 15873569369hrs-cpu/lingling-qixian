package com.kingzcheung.xime.aime

import com.kingzcheung.xime.aime.importer.ImportResult
import com.kingzcheung.xime.aime.importer.PersonaZipImporter
import com.kingzcheung.xime.aime.persona.PersonaParser
import com.kingzcheung.xime.aime.theme.KeyStyle
import com.kingzcheung.xime.aime.theme.parseAimeTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class PersonaZipImporterTest {
    @get:Rule val tmp = TemporaryFolder()

    private val personaJson = File("src/main/assets/aime/personas/deepseek/persona.json").readText()
        .replaceFirst("\"id\": \"deepseek\"", "\"id\": \"myp\"").replaceFirst("\"themeId\": \"deepseek\"", "\"themeId\": \"myp\"")
    private val themeJson = File("src/main/assets/aime/themes/gemini/theme.json").readText()
        .replaceFirst("\"id\": \"gemini\"", "\"id\": \"myp\"")

    private fun zip(vararg entries: Pair<String, ByteArray>): ByteArrayInputStream {
        val bos = ByteArrayOutputStream()
        ZipOutputStream(bos).use { z -> for ((n, b) in entries) { z.putNextEntry(ZipEntry(n)); z.write(b); z.closeEntry() } }
        return ByteArrayInputStream(bos.toByteArray())
    }

    private fun valid(theme: String = themeJson, persona: String = personaJson) = arrayOf(
        "persona.json" to persona.toByteArray(), "theme.json" to theme.toByteArray(), "avatar.webp" to ByteArray(1000))

    private val root get() = tmp.root
    private fun importer() = PersonaZipImporter(File(root, "personas").apply { mkdirs() })

    @Test fun validZipImports() {
        val r = importer().import(zip(*valid()))
        assertEquals(ImportResult.Ok("myp"), r)
        val dir = File(root, "personas/myp")
        assertTrue(File(dir, "persona.json").isFile && File(dir, "theme.json").isFile && File(dir, "avatar.webp").isFile)
        assertEquals("myp", PersonaParser.parse(File(dir, "persona.json").readText(), "test").id)
    }

    @Test fun zipSlipRejected() {
        val r = importer().import(zip(*valid(), "../evil.json" to "{}".toByteArray()))
        assertTrue(r is ImportResult.Rejected)
        assertFalse(File(root, "evil.json").exists())
        assertFalse(File(root, "personas/myp").exists())
    }

    @Test fun bigImageRejected() =
        assertTrue(importer().import(zip(*valid(), "bg.webp" to ByteArray(301 * 1024))) is ImportResult.Rejected)

    @Test fun totalOver20MbRejected() {
        val many = (0 until 70).map { "img$it.png" to ByteArray(299 * 1024) }.toTypedArray()
        assertTrue(importer().import(zip(*valid(), *many)) is ImportResult.Rejected)
    }

    @Test fun soRejected() = assertTrue(importer().import(zip(*valid(), "lib.so" to ByteArray(10))) is ImportResult.Rejected)

    @Test fun badIdRejected() {
        val bad = personaJson.replaceFirst("\"id\": \"myp\"", "\"id\": \"My-P\"")
        assertTrue(importer().import(zip(*valid(persona = bad))) is ImportResult.Rejected)
    }

    @Test fun missingPersonaRejected() =
        assertTrue(importer().import(zip("theme.json" to themeJson.toByteArray())) is ImportResult.Rejected)

    @Test fun unknownKeyStyleFallsBack() {
        val r = importer().import(zip(*valid(theme = themeJson.replace("\"catpaw\"", "\"laser\""))))
        assertEquals(ImportResult.Ok("myp"), r)
        assertEquals(KeyStyle.OUTLINE, parseAimeTheme(File(root, "personas/myp/theme.json").readText()).keyStyle)
    }

    @Test fun reimportReplaces() {
        importer().import(zip(*valid(), "old.png" to ByteArray(10)))
        importer().import(zip(*valid()))
        assertFalse(File(root, "personas/myp/old.png").exists())
    }
}
