package com.kingzcheung.xime.aime.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.kingzcheung.xime.aime.theme.AIME_THEME_PREFIX
import com.kingzcheung.xime.aime.theme.AimeThemeLoader
import com.kingzcheung.xime.ui.theme.openThemeImageStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 当前键盘主题是立绘皮肤时，应用内页面背景用对应人格的竖版立绘；不是就返回 null。 */
fun aimeAppBackground(themeId: String): String? =
    themeId.takeIf { it.startsWith(AIME_THEME_PREFIX) }?.let { AimeThemeLoader.themes[it.removePrefix(AIME_THEME_PREFIX)]?.appBackground }

/** 设置页最底层的立绘（IO 线程解码；页面本身的底色由 XimeTheme 调成半透明透出它）。 */
@Composable
fun AimeAppBackground(themeId: String) {
    val src = aimeAppBackground(themeId) ?: return
    val ctx = LocalContext.current
    var img by remember(src) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(src) {
        img = withContext(Dispatchers.IO) {
            runCatching { openThemeImageStream(ctx, src)?.use { BitmapFactory.decodeStream(it)?.asImageBitmap() } }.getOrNull()
        }
    }
    img?.let { Image(it, null, Modifier.fillMaxSize(), alignment = Alignment.TopCenter, contentScale = ContentScale.Crop) }
    // 唯一一层蒙雾；明暗按页面文字色判断（浅色主题文字深）。
    val dark = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.luminance() > 0.5f
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().background(com.kingzcheung.xime.aime.theme.appWash(dark)))
}
