package com.kingzcheung.xime.aime

import android.text.InputType
import android.view.inputmethod.EditorInfo
import com.kingzcheung.xime.aime.prefs.AimePrefs
import com.kingzcheung.xime.aime.prefs.MapStore
import com.kingzcheung.xime.aime.service.AutoConvertGate
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Review Focus 5：密码框、无痕输入、屏蔽 App、组字中都不能自动转换。 */
class AutoConvertGateTest {
    private val text = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_NORMAL
    private fun prefs(auto: Boolean = true) = AimePrefs(MapStore()).apply { autoConvert = auto; blockedPackages = setOf("com.bank") }

    @Test fun normalFieldAllowed() = assertTrue(AutoConvertGate.allowed(text, 0, "com.chat", false, prefs()))
    @Test fun passwordBlocked() {
        assertFalse(AutoConvertGate.allowed(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD, 0, "com.chat", false, prefs()))
        assertFalse(AutoConvertGate.allowed(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD, 0, "com.chat", false, prefs()))
        assertFalse(AutoConvertGate.allowed(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD, 0, "com.chat", false, prefs()))
        assertFalse(AutoConvertGate.allowed(InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD, 0, "com.chat", false, prefs()))
    }
    @Test fun incognitoBlocked() = assertFalse(AutoConvertGate.allowed(text, EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING, "com.chat", false, prefs()))
    @Test fun blockedPackage() = assertFalse(AutoConvertGate.allowed(text, 0, "com.bank", false, prefs()))
    @Test fun composingBlocked() = assertFalse(AutoConvertGate.allowed(text, 0, "com.chat", true, prefs()))
    @Test fun autoOff() = assertFalse(AutoConvertGate.allowed(text, 0, "com.chat", false, prefs(auto = false)))
    @Test fun nonTextBlocked() = assertFalse(AutoConvertGate.allowed(InputType.TYPE_CLASS_PHONE, 0, "com.chat", false, prefs()))
}
