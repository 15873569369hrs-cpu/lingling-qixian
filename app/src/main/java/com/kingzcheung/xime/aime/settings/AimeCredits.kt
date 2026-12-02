package com.kingzcheung.xime.aime.settings

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.twotone.Face
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext

/** 关于页里的「泠泠七弦素材」条目：点开显示 CREDITS.md（素材来源与 CC BY-NC-SA 署名）。 */
@Composable
fun AimeCreditsItem(row: @Composable (ImageVector, String, () -> Unit) -> Unit) {
    val ctx = LocalContext.current
    var open by remember { mutableStateOf(false) }
    row(Icons.TwoTone.Face, "泠泠七弦素材") { open = true }
    if (open) {
        val text = remember { runCatching { ctx.assets.open("aime/CREDITS.md").bufferedReader().use { it.readText() } }.getOrDefault("") }
        AlertDialog(onDismissRequest = { open = false }, confirmButton = { TextButton({ open = false }) { Text("好") } },
            title = { Text("素材来源与授权") },
            text = { Text(text.replace("|", " ").replace("---", ""), Modifier.verticalScroll(rememberScrollState())) })
    }
}
