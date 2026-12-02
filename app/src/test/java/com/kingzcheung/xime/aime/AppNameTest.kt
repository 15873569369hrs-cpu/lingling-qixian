package com.kingzcheung.xime.aime

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** 用户 12-02：应用改名「泠泠七弦」。桌面名、设置页标题、系统输入法列表里的名字都要换。 */
class AppNameTest {
    private val main = File("src/main")
    private fun read(p: String) = File(main, p).readText()

    @Test fun launcherAndSettingsTitleUseNewName() {
        val strings = read("res/values/strings.xml")
        assertTrue("<string name=\"app_name\" translatable=\"false\">泠泠七弦</string>" in strings)
        assertTrue("<string name=\"settings_title\">泠泠七弦 设置</string>" in strings)
        // 首页「启用/选择输入法」「关于」也是资源里的字（录教程时发现还写着 CyIME）
        assertTrue("<string name=\"item_about_title\">关于 泠泠七弦</string>" in strings)
        assertTrue("<string name=\"item_enable_ime_summary\">在系统设置中启用 泠泠七弦</string>" in strings)
    }

    @Test fun systemInputMethodListUsesNewName() {
        val manifest = read("AndroidManifest.xml")
        assertTrue("android:label=\"泠泠七弦\"" in manifest)
    }

    @Test fun oldNameIsGoneFromScreens() {
        val about = read("java/com/kingzcheung/xime/ui/settings/AboutScreen.kt")
        assertFalse("七嘴八舌 · Chatterkey" in about)
        assertFalse("七嘴八舌素材" in read("java/com/kingzcheung/xime/aime/settings/AimeCredits.kt"))
    }
}
