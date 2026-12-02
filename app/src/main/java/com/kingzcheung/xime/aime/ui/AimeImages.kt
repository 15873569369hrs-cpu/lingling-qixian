package com.kingzcheung.xime.aime.ui

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/** 头像与 Q 版立绘：在 IO 线程解码并缓存，不在主线程读 assets。 */
object AimeImages {
    private val cache = ConcurrentHashMap<String, ImageBitmap>()

    /** 先找 assets；找不到再找导入人格包目录（aime/themes/<id>/x → files/aime/personas/<id>/x）。 */
    fun load(context: Context, path: String): ImageBitmap? = cache[path] ?: (runCatching {
        context.assets.open(path).use { BitmapFactory.decodeStream(it) }
    }.getOrNull() ?: runCatching {
        val user = java.io.File(context.filesDir, path.replaceFirst("aime/themes/", "aime/personas/"))
        if (user.isFile) BitmapFactory.decodeFile(user.path) else null
    }.getOrNull())?.asImageBitmap()?.also { cache[path] = it }

    fun invalidate() = cache.clear()

    @Composable
    fun rememberImage(path: String): ImageBitmap? {
        val ctx = LocalContext.current.applicationContext
        return produceState(cache[path], path) { value = withContext(Dispatchers.IO) { load(ctx, path) } }.value
    }

    fun avatar(id: String) = "aime/themes/$id/avatar.webp"
    fun chibi(id: String, mood: String) = "aime/themes/$id/chibi_$mood.webp"
}
