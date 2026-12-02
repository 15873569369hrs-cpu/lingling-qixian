package com.kingzcheung.xime.aime.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Shader
import android.os.Build
import java.io.File

/**
 * 混合模式的立绘背景：按成员顺序每人一竖条（取各自立绘中间那段），接缝处一道柔光。
 * 生成在 files/aime/combo/<ids>.webp（路径见 [comboBackgroundPath]），只保留最近几种组合。在 IO 线程调用。
 */
object ComboBackground {
    private const val W = 1440
    private const val H = 1200
    private const val KEEP = 6

    /** 生成（已存在就跳过）；成员图读不到或不足 2 位时返回 false。 */
    fun ensure(context: Context, ids: List<String>): Boolean {
        if (ids.size < 2) return false
        val out = File(context.filesDir, comboBackgroundPath(ids).removePrefix("/"))
        if (out.isFile) { out.setLastModified(System.currentTimeMillis()); return true }
        val members = ids.map { decode(context, it) ?: return false }
        val canvas = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val c = Canvas(canvas)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        val n = members.size
        for ((i, bmp) in members.withIndex()) {
            val x0 = i * W / n; val x1 = (i + 1) * W / n
            val scale = maxOf(W.toFloat() / bmp.width, H.toFloat() / bmp.height)
            val sw = ((x1 - x0) / scale).toInt(); val sh = (H / scale).toInt()
            val sx = (bmp.width - sw) / 2; val sy = (bmp.height - sh) / 2
            c.drawBitmap(bmp, Rect(sx, sy, sx + sw, sy + sh), Rect(x0, 0, x1, H), paint)
            bmp.recycle()
        }
        val seam = Paint()
        for (i in 1 until n) {
            val x = (i * W / n).toFloat(); val half = 28f
            seam.shader = LinearGradient(x - half, 0f, x + half, 0f, intArrayOf(0x00FFFFFF, 0x99FFFFFF.toInt(), 0x00FFFFFF),
                floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
            c.drawRect(x - half, 0f, x + half, H.toFloat(), seam)
        }
        out.parentFile?.mkdirs()
        val tmp = File(out.parentFile, out.name + ".tmp")
        @Suppress("DEPRECATION")
        val format = if (Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
        tmp.outputStream().use { canvas.compress(format, 82, it) }
        canvas.recycle()
        if (!tmp.renameTo(out)) { tmp.delete(); return false }
        prune(out.parentFile!!)
        return true
    }

    private fun decode(context: Context, id: String): Bitmap? {
        val user = File(context.filesDir, "aime/personas/$id/${AimeThemeLoader.BG_KEYBOARD}")
        return runCatching {
            if (user.isFile) BitmapFactory.decodeFile(user.path)
            else context.assets.open("aime/themes/$id/${AimeThemeLoader.BG_KEYBOARD}").use { BitmapFactory.decodeStream(it) }
        }.getOrNull()
    }

    private fun prune(dir: File) {
        dir.listFiles { f -> f.name.endsWith(".webp") }.orEmpty().sortedByDescending { it.lastModified() }.drop(KEEP).forEach { it.delete() }
    }
}
