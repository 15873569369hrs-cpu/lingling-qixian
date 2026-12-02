package com.kingzcheung.xime.aime.persona

/**
 * 一个人格来源：[files] 返回 "<id>/persona.json" → 内容。Android 上分别对应 assets/aime/personas
 * 与 filesDir/aime/personas（用户导入）；JVM 单测直接给 Map。
 */
class PersonaSource(val name: String, val files: () -> Map<String, String>)

/** 按来源顺序加载，后面的来源覆盖同 id（用户目录覆盖内置）。结果按 order 排序。 */
class PersonaRepository(private val sources: List<PersonaSource>) {
    private val cache: Map<String, PersonaSpec> by lazy { load() }

    private fun load(): Map<String, PersonaSpec> {
        val out = LinkedHashMap<String, PersonaSpec>()
        for (src in sources) {
            for ((path, json) in src.files().toSortedMap()) {
                if (!path.endsWith("/persona.json")) continue
                val spec = PersonaParser.parse(json, "${src.name}/$path")
                out[spec.id] = spec
            }
        }
        return out
    }

    fun all(): List<PersonaSpec> = cache.values.sortedBy { it.order }

    fun get(id: String): PersonaSpec? = cache[id]
}
