package com.kingzcheung.xime.aime

import com.kingzcheung.xime.aime.persona.PersonaParseException
import com.kingzcheung.xime.aime.persona.PersonaRepository
import com.kingzcheung.xime.aime.persona.PersonaSource
import com.kingzcheung.xime.aime.post.PostProcessor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class PersonaRepositoryTest {
    @Test
    fun sevenPersonasInOrder() {
        val ids = AimeTestData.repo.all().map { it.id }
        assertEquals(listOf("claude", "gpt", "gemini", "deepseek", "grok", "doubao", "chaos"), ids)
        assertEquals("防御龙", AimeTestData.repo.get("gpt")!!.displayName)
        assertTrue(AimeTestData.repo.get("chaos")!!.isMix)
    }

    @Test
    fun userSourceOverridesSameId() {
        val gpt = AimeTestData.assetsSource.files()["gpt/persona.json"]!!
        val user = PersonaSource("user") { mapOf("gpt/persona.json" to gpt.replace("\"防御龙\"", "\"我的龙\"")) }
        val repo = PersonaRepository(listOf(AimeTestData.assetsSource, user))
        assertEquals("我的龙", repo.get("gpt")!!.displayName)
        assertEquals(7, repo.all().size)
    }

    @Test
    fun missingFieldReportsSourceAndField() {
        val bad = PersonaSource("user") { mapOf("x/persona.json" to """{"id":"x","order":9}""") }
        val e = assertThrows(PersonaParseException::class.java) { PersonaRepository(listOf(bad)).all() }
        assertEquals("user/x/persona.json: missing field 'displayName'", e.message)
    }

    @Test
    fun ownSamplesPassPostProcess() {
        for (p in AimeTestData.repo.all().filter { !it.isMix }) {
            for ((s, o) in p.samples) {
                val r = PostProcessor.process(p, s, o)
                assertFalse("${p.id}: $s → $o (${r.reason})", r.needsRetry)
            }
        }
    }
}
