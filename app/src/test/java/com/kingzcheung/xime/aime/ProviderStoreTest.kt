package com.kingzcheung.xime.aime

import com.kingzcheung.xime.aime.backend.Protocol
import com.kingzcheung.xime.aime.backend.ProviderConfig
import com.kingzcheung.xime.aime.prefs.MapStore
import com.kingzcheung.xime.aime.provider.ProviderStore
import com.kingzcheung.xime.plugin.ValueCipher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderStoreTest {
    private val cipher = object : ValueCipher {
        override fun encrypt(plain: String) = "enc:" + plain.reversed()
        override fun decrypt(stored: String) = stored.removePrefix("enc:").reversed()
    }
    private val key = "sk-test-SECRET-123"
    private fun cfg(id: String) = ProviderConfig(id, "名$id", Protocol.OPENAI, "https://api.example.com", key, "m")

    @Test fun keyOnlyStoredEncrypted() {
        val s = MapStore(); val ps = ProviderStore(s, cipher)
        ps.upsert(cfg("a"))
        val dump = s.dump()
        assertFalse(dump, key in dump); assertTrue("enc:" in dump)
        assertEquals(key, ps.list().single().apiKey)
    }

    @Test fun removeAndDefault() {
        val ps = ProviderStore(MapStore(), cipher)
        assertNull(ps.default)
        ps.upsert(cfg("a")); ps.upsert(cfg("b")); ps.defaultId = "b"
        assertEquals("b", ps.default!!.id)
        ps.remove("b"); assertEquals("a", ps.default!!.id)
        ps.remove("a"); assertTrue(ps.list().isEmpty()); assertNull(ps.default)
    }

    @Test fun upsertReplacesSameId() {
        val ps = ProviderStore(MapStore(), cipher)
        ps.upsert(cfg("a")); ps.upsert(cfg("a").copy(model = "m2"))
        assertEquals(listOf("m2"), ps.list().map { it.model })
    }
}
