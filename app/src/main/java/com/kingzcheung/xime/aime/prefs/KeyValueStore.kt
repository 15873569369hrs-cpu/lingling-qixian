package com.kingzcheung.xime.aime.prefs

import android.content.SharedPreferences

/** 极简字符串键值存储，便于单测替换 SharedPreferences。 */
interface KeyValueStore {
    fun getString(key: String): String?
    fun putString(key: String, value: String)
    fun remove(key: String)
}

class SharedPrefsStore(private val sp: SharedPreferences) : KeyValueStore {
    override fun getString(key: String): String? = sp.getString(key, null)
    override fun putString(key: String, value: String) { sp.edit().putString(key, value).apply() }
    override fun remove(key: String) { sp.edit().remove(key).apply() }
}

class MapStore : KeyValueStore {
    private val map = sortedMapOf<String, String>()
    override fun getString(key: String): String? = map[key]
    override fun putString(key: String, value: String) { map[key] = value }
    override fun remove(key: String) { map.remove(key) }
    fun dump(): String = map.toString()
}
