package com.kingzcheung.xime.aime

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 单测跑在 JVM 上，Android 用的是 ICU 正则：JVM 接受的 (?U) 等内联标志在 ICU 里是语法错误，
 * 会让键盘在第一次转换时崩溃（2026-12-02 真机事故）。这里扫源码，禁止 ICU 不支持的写法。
 */
class AndroidRegexCompatTest {
    private val banned = listOf("(?U)", "UNICODE_CHARACTER_CLASS")

    @Test fun noIcuIncompatibleRegexSyntax() {
        val root = File("src/main/java/com/kingzcheung/xime/aime")
        val hits = root.walk().filter { it.extension == "kt" }.flatMap { f ->
            f.readLines().mapIndexedNotNull { i, line -> banned.firstOrNull { it in line }?.let { "${f.name}:${i + 1}: $it" } }
        }.toList()
        assertTrue("ICU 不支持的正则写法：\n" + hits.joinToString("\n"), hits.isEmpty())
    }
}
