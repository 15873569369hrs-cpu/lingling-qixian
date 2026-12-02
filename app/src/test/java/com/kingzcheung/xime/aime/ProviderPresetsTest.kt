package com.kingzcheung.xime.aime

import com.kingzcheung.xime.aime.provider.Lineage
import com.kingzcheung.xime.aime.provider.ProviderPresets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderPresetsTest {
    private val all = ProviderPresets.all

    @Test fun fourteenProvidersDeepSeekFirst() {
        assertEquals(14, all.size)
        assertEquals(14, all.map { it.id }.toSet().size)
        assertEquals("deepseek", all[0].id)
        assertEquals("deepseek-flash", all[0].recommendedModel)
    }

    @Test fun urlsSecure() {
        for (p in all) {
            assertTrue(p.id, p.applyUrl.startsWith("https://"))
            if (p.id == "ollama") assertEquals("http://localhost:11434/v1", p.baseUrl)
            else assertTrue(p.id, p.baseUrl.startsWith("https://"))
        }
    }

    @Test fun lineage() {
        val expected = mapOf("anthropic" to Lineage.ANTHROPIC, "openai" to Lineage.OPENAI, "google" to Lineage.GOOGLE,
            "deepseek" to Lineage.DEEPSEEK, "xai" to Lineage.XAI, "volcengine" to Lineage.SEED)
        for (p in all) assertEquals(p.id, expected[p.id] ?: Lineage.MIXED, p.lineage)
        assertEquals(expected.keys, all.filter { it.lineage != Lineage.MIXED }.map { it.id }.toSet())
    }
}
