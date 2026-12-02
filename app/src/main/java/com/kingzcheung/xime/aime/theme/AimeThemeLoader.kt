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
        themes = out
        return out
    }

    fun schemes(context: Context): List<KeyboardColorScheme> = load(context).values.map { it.toColorScheme() }
}
