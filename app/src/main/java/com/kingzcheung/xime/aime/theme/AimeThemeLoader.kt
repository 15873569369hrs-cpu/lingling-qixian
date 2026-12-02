package com.kingzcheung.xime.aime.theme

import android.content.Context
import android.util.Log
import com.kingzcheung.xime.ui.theme.KeyboardColorScheme

/** 读 assets/aime/themes/<id>/theme.json，注册到 KeyboardThemes。 */
object AimeThemeLoader {
    private const val DIR = "aime/themes"
    @Volatile var themes: Map<String, AimeTheme> = emptyMap(); private set

    fun load(context: Context): Map<String, AimeTheme> {
        val out = linkedMapOf<String, AimeTheme>()
        for (id in context.assets.list(DIR).orEmpty().sorted()) {
            runCatching {
                context.assets.open("$DIR/$id/theme.json").bufferedReader().use { parseAimeTheme(it.readText()) }
            }.onSuccess { out[it.id] = it }.onFailure { Log.w("AimeTheme", "skip $id: ${it.message}") }
        }
        // 导入的人格包：files/aime/personas/<id>/theme.json，同 id 覆盖内置。
        val userRoot = java.io.File(context.filesDir, "aime/personas")
        userRoot.listFiles().orEmpty().sortedBy { it.name }.forEach { dir ->
            val f = java.io.File(dir, "theme.json")
            if (f.isFile) runCatching { parseAimeTheme(f.readText()) }.onSuccess { out[it.id] = it }
        }
        // 立绘背景：内置在 assets/aime/themes/<id>/，导入的在 files/aime/personas/<id>/（同名覆盖）。
        for ((id, t) in out.toMap()) {
            val assetFiles = context.assets.list("$DIR/$id").orEmpty().toSet()
            fun art(name: String) = artPath(id, name, name in assetFiles, java.io.File(userRoot, "$id/$name").isFile)
            var bg = art(BG_KEYBOARD)
            if (id == "chaos" && comboIds.size >= 2) {
                val combo = comboBackgroundPath(comboIds)
                if (java.io.File(context.filesDir, combo.removePrefix("/")).isFile) bg = combo
            }
            out[id] = t.copy(background = bg, appBackground = art(BG_APP))
        }
        themes = out
        return out
    }

    const val BG_KEYBOARD = "bg_keyboard.webp"
    const val BG_APP = "bg_app.webp"

    /** 混合模式当前成员；有对应拼图文件时混合皮肤用它（AimeController 设置后重载主题）。 */
    @Volatile var comboIds: List<String> = emptyList()

    /** 立绘文件的主题图片路径：导入的人格包优先（files/ 下，以 / 开头），其次内置 assets。 */
    fun artPath(id: String, name: String, inAssets: Boolean, inUser: Boolean): String? = when {
        inUser -> "/aime/personas/$id/$name"
        inAssets -> "$DIR/$id/$name"
        else -> null
    }

    fun schemes(context: Context): List<KeyboardColorScheme> = load(context).values.map { it.toColorScheme() }
}
