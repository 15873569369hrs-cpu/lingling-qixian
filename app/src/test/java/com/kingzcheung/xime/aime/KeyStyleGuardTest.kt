package com.kingzcheung.xime.aime

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingzcheung.xime.aime.theme.AimeSkinState
import com.kingzcheung.xime.aime.theme.AimeThemeLoader
import com.kingzcheung.xime.aime.theme.KeyStyle
import com.kingzcheung.xime.aime.theme.keyStyleDecoration
import com.kingzcheung.xime.settings.SettingsPreferences
import com.kingzcheung.xime.viewmodel.ThemeSettingsViewModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

/**
 * 回归测试：
 * 1. 验证 [keyStyleDecoration] 在 KeyStyle.LACE + 立绘模式下遇到零高度/零宽度按键时不会触发死循环；
 * 2. 验证通过 [ThemeSettingsViewModel.setColorTheme] 切出 AI 娘皮肤时会同步清空 [AimeSkinState]。
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = Application::class)
class KeyStyleGuardTest {
    @get:Rule
    val rule = createComposeRule()

    private fun prepareDeepSeekTheme(app: Application) {
        if ("deepseek" in AimeThemeLoader.load(app)) return
        // Robolectric 单元测试默认可能未合并 assets/，借助用户人格目录注入真实 deepseek 主题配置
        val dir = File(app.filesDir, "aime/personas/deepseek").apply { mkdirs() }
        val assetJson = File("src/main/assets/aime/themes/deepseek/theme.json")
        File(dir, "theme.json").writeText(assetJson.readText())
        File(dir, AimeThemeLoader.BG_KEYBOARD).createNewFile()
        AimeThemeLoader.load(app)
    }

    @After
    fun tearDown() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        File(app.filesDir, "aime/personas/deepseek").deleteRecursively()
        AimeSkinState.sync("dynamic", emptyList())
    }

    @Test
    fun laceWavesWithZeroDimensionDoesNotHang() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        prepareDeepSeekTheme(app)
        AimeSkinState.sync("aime_deepseek", emptyList())
        assertEquals(KeyStyle.LACE, AimeSkinState.keyStyle.value)
        assertTrue(AimeSkinState.art.value)

        // 模拟空格键/回车键首帧 width > 0 但 height == 0（以及反向）时的绘制，修复前此处 waves() 会因 step == 0f 死循环
        rule.setContent {
            Box(
                Modifier
                    .requiredSize(width = 120.dp, height = 0.dp)
                    .keyStyleDecoration(
                        style = KeyStyle.LACE,
                        pressed = false,
                        accent = Color.Cyan,
                        isSpace = true,
                    )
            )
            Box(
                Modifier
                    .requiredSize(width = 80.dp, height = 0.dp)
                    .keyStyleDecoration(
                        style = KeyStyle.LACE,
                        pressed = true,
                        accent = Color.Cyan,
                        isEnter = true,
                    )
            )
            Box(
                Modifier
                    .requiredSize(width = 0.dp, height = 44.dp)
                    .keyStyleDecoration(
                        style = KeyStyle.LACE,
                        pressed = false,
                        accent = Color.Cyan,
                        isSpace = true,
                    )
            )
        }
        rule.waitForIdle()
    }

    @Test
    fun switchingColorThemeSyncsAndClearsAimeSkinState() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        prepareDeepSeekTheme(app)
        AimeSkinState.sync("aime_deepseek", emptyList())
        assertEquals(KeyStyle.LACE, AimeSkinState.keyStyle.value)
        assertTrue(AimeSkinState.art.value)

        val vm = ThemeSettingsViewModel(app)
        vm.setColorTheme("dynamic")

        assertEquals("dynamic", SettingsPreferences.getKeyboardTheme(app))
        assertEquals("dynamic", vm.uiState.value.colorTheme)
        assertNull(AimeSkinState.keyStyle.value)
        assertNull(AimeSkinState.combo.value)
        assertFalse(AimeSkinState.art.value)
        assertFalse(AimeSkinState.effects.value)
    }
}
