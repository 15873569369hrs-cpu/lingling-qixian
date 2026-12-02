package com.kingzcheung.xime.aime.service

import android.text.InputType
import android.view.inputmethod.EditorInfo
import com.kingzcheung.xime.aime.prefs.AimePrefs

/** 自动转换的总闸：只在普通文本框、非无痕、非屏蔽 App、非组字中，且用户已开启时放行。 */
object AutoConvertGate {
    private val PASSWORD_VARIATIONS = setOf(
        InputType.TYPE_TEXT_VARIATION_PASSWORD,
        InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
        InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
    )

    fun isSensitive(inputType: Int, imeOptions: Int): Boolean {
        val cls = inputType and InputType.TYPE_MASK_CLASS
        val variation = inputType and InputType.TYPE_MASK_VARIATION
        if (cls != InputType.TYPE_CLASS_TEXT) return true
        if (variation in PASSWORD_VARIATIONS) return true
        return imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0
    }

    fun allowed(inputType: Int, imeOptions: Int, packageName: String?, composing: Boolean, prefs: AimePrefs): Boolean =
        prefs.autoConvert && !composing && !isSensitive(inputType, imeOptions) &&
            (packageName == null || packageName !in prefs.blockedPackages)
}
