package com.kingzcheung.xime.aime

import com.kingzcheung.xime.aime.backend.BackendMode
import com.kingzcheung.xime.aime.prefs.AimePrefs
import com.kingzcheung.xime.aime.prefs.MapStore
import com.kingzcheung.xime.aime.prefs.SavedCombo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class AimePrefsTest {
    private val all6 = listOf("claude", "gpt", "gemini", "deepseek", "grok", "doubao")

    @Test fun defaults() {
        val p = AimePrefs(MapStore())
        assertEquals("deepseek", p.currentPersona)
        assertEquals(all6, p.mixIds)
        assertEquals(emptyList<SavedCombo>(), p.savedCombos)
        assertFalse(p.autoConvert); assertFalse(p.autoConsentShown)
        assertEquals(800L, p.debounceMs); assertEquals(1, p.candidateCount)
        assertEquals(emptySet<String>(), p.blockedPackages)
        assertTrue(p.linkSkin); assertTrue(p.barVisible)
        assertEquals(BackendMode.REMOTE, p.backendMode)
        assertEquals(emptyMap<String, Pair<String, String>>(), p.personaBinding)
    }

    @Test fun clamps() {
        val p = AimePrefs(MapStore())
        p.debounceMs = 100; assertEquals(500L, p.debounceMs)
        p.debounceMs = 9999; assertEquals(2000L, p.debounceMs)
        p.candidateCount = 0; assertEquals(1, p.candidateCount)
        p.candidateCount = 7; assertEquals(3, p.candidateCount)
    }

    @Test fun invalidMixRejectedAndKept() {
        val p = AimePrefs(MapStore())
        p.mixIds = listOf("gemini", "grok")
        assertThrows(IllegalArgumentException::class.java) { p.mixIds = listOf("gemini") }
        assertEquals(listOf("gemini", "grok"), p.mixIds)
    }

    @Test fun corruptMixFallsBackToAll() {
        val s = MapStore(); s.putString("aime_mix_ids", "gemini,nope")
        assertEquals(all6, AimePrefs(s).mixIds)
    }

    @Test fun fourthComboEvictsOldest() {
        val p = AimePrefs(MapStore())
        for (i in 1..4) p.saveCombo(SavedCombo("组合$i", listOf("gemini", "grok")))
        assertEquals(listOf("组合2", "组合3", "组合4"), p.savedCombos.map { it.name })
    }

    @Test fun roundTrips() {
        val s = MapStore(); val p = AimePrefs(s)
        p.currentPersona = "gemini"; p.blockedPackages = setOf("com.bank"); p.backendMode = BackendMode.RULES
        p.personaBinding = mapOf("gpt" to ("p1" to "deepseek-flash"))
        val q = AimePrefs(s)
        assertEquals("gemini", q.currentPersona); assertEquals(setOf("com.bank"), q.blockedPackages)
        assertEquals(BackendMode.RULES, q.backendMode); assertEquals(mapOf("gpt" to ("p1" to "deepseek-flash")), q.personaBinding)
    }

    @Test fun artSkinPrefs() {
        val p = AimePrefs(MapStore())
        assertFalse(p.autoReplace)
        assertTrue(p.artEffects)
        p.autoReplace = true; p.artEffects = false
        assertTrue(p.autoReplace)
        assertFalse(p.artEffects)
    }
}
