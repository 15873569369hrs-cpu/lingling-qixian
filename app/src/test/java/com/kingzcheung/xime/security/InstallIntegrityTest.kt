package com.kingzcheung.xime.security

import org.junit.Assert.assertEquals
import org.junit.Test

class InstallIntegrityTest {

    private val official = InstallIntegrity.OFFICIAL_CERTS.first()
    private val other = "0".repeat(64)

    @Test
    fun authorKeyIsOfficial() {
        assertEquals(InstallIntegrity.Result.OFFICIAL, InstallIntegrity.classify(listOf(official), listOf(official)))
        assertEquals(InstallIntegrity.Result.OFFICIAL, InstallIntegrity.classify(listOf(official.uppercase()), emptyList()))
    }

    @Test
    fun resignedPackageIsForeign() {
        assertEquals(InstallIntegrity.Result.FOREIGN, InstallIntegrity.classify(listOf(other), listOf(other)))
    }

    @Test
    fun extraSignerNextToAuthorKeyIsForeign() {
        assertEquals(InstallIntegrity.Result.FOREIGN, InstallIntegrity.classify(listOf(official, other), emptyList()))
    }

    @Test
    fun rotatedFromAuthorKeyIsOfficial() {
        assertEquals(InstallIntegrity.Result.OFFICIAL, InstallIntegrity.classify(listOf(other), listOf(official, other)))
    }

    @Test
    fun unreadableSignatureDoesNotWarn() {
        assertEquals(InstallIntegrity.Result.UNKNOWN, InstallIntegrity.classify(emptyList(), emptyList()))
    }

    @Test
    fun chatterkeyOwnKeyIsOfficial() {
        // 七嘴八舌是自己签名的 fork（用户 12-02「把非官方安装包的弹窗去掉」）；别人重签仍然提示
        val fork = "95d278f3713bf9f464910d0cc60988f783edc68ae129876ec009498b0351a5f9"
        assertEquals(InstallIntegrity.Result.OFFICIAL, InstallIntegrity.classify(listOf(fork), listOf(fork)))
        assertEquals(InstallIntegrity.Result.FOREIGN, InstallIntegrity.classify(listOf(other), listOf(other)))
    }
}
