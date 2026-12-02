package com.kingzcheung.xime.aime.importer

import com.kingzcheung.xime.aime.persona.PersonaParser
import com.kingzcheung.xime.aime.theme.parseAimeTheme
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.util.zip.ZipInputStream

sealed interface ImportResult {
    data class Ok(val id: String) : ImportResult
    data class Rejected(val reason: String) : ImportResult
}

/**
 * 导入人格包 zip（spec §8.1）：总大小 ≤ 20MB、单图 ≤ 300KB、只收 .json/.webp/.png、防 zip-slip、id 只允许 [a-z0-9_]。
 * 先整包读进内存校验，全部通过才写盘；写到临时目录再改名，失败不留半个人格。
 */
class PersonaZipImporter(private val targetDir: File) {
    private class Reject(msg: String) : Exception(msg)

    fun import(zip: InputStream): ImportResult = try {
        val files = readAll(zip)
        val personaText = files["persona.json"]?.toString(Charsets.UTF_8) ?: throw Reject("缺少 persona.json")
        val persona = try { PersonaParser.parse(personaText, "zip") } catch (e: Exception) { throw Reject("persona.json 无效：${e.message}") }
        if (!ID.matches(persona.id)) throw Reject("id 只能用小写字母、数字和下划线：${persona.id}")
        files["theme.json"]?.let { t ->
            try { parseAimeTheme(t.toString(Charsets.UTF_8)) } catch (e: Exception) { throw Reject("theme.json 无效：${e.message}") }
        }
        write(persona.id, files)
        ImportResult.Ok(persona.id)
    } catch (e: Reject) {
        ImportResult.Rejected(e.message.orEmpty())
    } catch (e: java.util.zip.ZipException) {
        ImportResult.Rejected("不是有效的 zip")
    }

    private fun readAll(input: InputStream): Map<String, ByteArray> {
        val out = linkedMapOf<String, ByteArray>()
        var total = 0L
        ZipInputStream(input).use { z ->
            while (true) {
                val e = z.nextEntry ?: break
                if (e.isDirectory) continue
                val name = safeName(e.name)
                val ext = name.substringAfterLast('.', "").lowercase()
                if (ext !in ALLOWED) throw Reject("不支持的文件类型：$name")
                val cap = if (ext == "json") MAX_JSON else MAX_IMAGE
                val buf = ByteArrayOutputStream()
                val chunk = ByteArray(8192)
                while (true) {
                    val n = z.read(chunk); if (n < 0) break
                    buf.write(chunk, 0, n); total += n
                    if (buf.size() > cap) throw Reject("文件过大：$name")
                    if (total > MAX_TOTAL) throw Reject("人格包超过 20MB")
                }
                out[name] = buf.toByteArray()
            }
        }
        if (out.isEmpty()) throw Reject("空的人格包")
        return out
    }

    /** 拒绝绝对路径、反斜杠、.. 段；返回规范化后的相对路径。 */
    private fun safeName(raw: String): String {
        if (raw.startsWith("/") || raw.contains(92.toChar()) || raw.contains(':')) throw Reject("非法路径：$raw")
        val parts = raw.split('/').filter { it.isNotEmpty() && it != "." }
        if (parts.isEmpty() || parts.any { it == ".." }) throw Reject("非法路径：$raw")
        return parts.joinToString("/")
    }

    private fun write(id: String, files: Map<String, ByteArray>) {
        targetDir.mkdirs()
        val root = targetDir.canonicalFile
        val tmp = File(root, ".import-$id").apply { deleteRecursively(); mkdirs() }
        try {
            for ((name, bytes) in files) {
                val f = File(tmp, name).canonicalFile
                if (!f.path.startsWith(tmp.canonicalPath + File.separator)) throw Reject("非法路径：$name")
                f.parentFile?.mkdirs(); f.writeBytes(bytes)
            }
            val dest = File(root, id)
            dest.deleteRecursively()
            if (!tmp.renameTo(dest)) throw Reject("写入失败")
        } finally {
            tmp.deleteRecursively()
        }
    }

    companion object {
        val ID = Regex("^[a-z0-9_]{1,32}$")
        private val ALLOWED = setOf("json", "webp", "png")
        const val MAX_IMAGE = 300 * 1024
        const val MAX_JSON = 1024 * 1024
        const val MAX_TOTAL = 20L * 1024 * 1024
    }
}
