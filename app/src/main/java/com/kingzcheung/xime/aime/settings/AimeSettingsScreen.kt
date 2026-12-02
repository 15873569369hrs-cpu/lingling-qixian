package com.kingzcheung.xime.aime.settings

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.kingzcheung.xime.aime.backend.BackendMode
import com.kingzcheung.xime.aime.importer.ImportResult
import com.kingzcheung.xime.aime.importer.PersonaZipImporter
import com.kingzcheung.xime.aime.service.AimeController
import com.kingzcheung.xime.ui.theme.KeyboardThemes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private sealed interface Page {
    data object Main : Page
    data class Provider(val id: String?, val presetId: String? = null) : Page
    data object Recommend : Page
    data object Binding : Page
    data object Blocked : Page
}

/** 设置 › AI 娘（spec §6.4）。子页用页内状态切换，一个路由承载。 */
@Composable
fun AimeSettingsScreen(onBack: () -> Unit, onOpenKeyboardSettings: () -> Unit) {
    val ctx = LocalContext.current
    remember { AimeController.init(ctx) }
    var page by remember { mutableStateOf<Page>(Page.Main) }
    BackHandler(page != Page.Main) { page = Page.Main }
    when (val p = page) {
        Page.Main -> MainPage(onBack, onOpenKeyboardSettings) { page = it }
        is Page.Provider -> ProviderEditScreen(p.id, p.presetId) { page = Page.Main }
        Page.Recommend -> RecommendScreen(onBack = { page = Page.Main }, onAdd = { page = Page.Provider(null, it) })
        Page.Binding -> PersonaBindingScreen { page = Page.Main }
        Page.Blocked -> BlockedAppsScreen { page = Page.Main }
    }
}

@Composable
private fun MainPage(onBack: () -> Unit, onOpenKeyboardSettings: () -> Unit, go: (Page) -> Unit) {
    val ctx = LocalContext.current
    val prefs = AimeController.prefs
    val providers = AimeController.providers
    var tick by remember { mutableIntStateOf(0) }
    fun bump() { tick++ }
    val scope = rememberCoroutineScope()
    var importMsg by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    ctx.contentResolver.openInputStream(uri)!!.use { PersonaZipImporter(File(ctx.filesDir, "aime/personas")).import(it) }
                }.getOrElse { ImportResult.Rejected("读取失败") }
            }
            importMsg = when (r) {
                is ImportResult.Ok -> { AimeController.reloadPersonas(); withContext(Dispatchers.IO) { KeyboardThemes.reload(ctx) }; "已导入：${r.id}" }
                is ImportResult.Rejected -> "导入失败：${r.reason}"
            }
        }
    }

    // 滚动位置放在 key(tick) 外面：改一个设置会按 tick 重建列表来重读偏好，但不能把页面弹回顶部（用户 12-02）。
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    var tryText by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    Scaffold(topBar = { AimeTopBar("AI 娘", onBack) }) { pad ->
        androidx.compose.runtime.key(tick) {
            LazyColumn(Modifier.fillMaxSize().padding(pad), state = listState) {
                item {
                    // 配好服务商后就地试一句，不用切到别的应用（教程视频也在这里演示）。
                    AimeCard("试一试") {
                        androidx.compose.material3.OutlinedTextField(tryText, { tryText = it }, Modifier.fillMaxWidth(),
                            placeholder = { Text("在这里打一句话，再点键盘上方的 AI 娘转换") }, minLines = 2)
                    }
                }
                item {
                    AimeCard("转换后端") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(BackendMode.REMOTE to "云 API", BackendMode.RULES to "本地规则", BackendMode.OFF to "关闭").forEach { (m, label) ->
                                FilterChip(prefs.backendMode == m || (m == BackendMode.REMOTE && prefs.backendMode == BackendMode.REMOTE_RULES_ON_FAILURE),
                                    onClick = { prefs.backendMode = m; bump() }, label = { Text(label) })
                            }
                        }
                        if (prefs.backendMode == BackendMode.REMOTE || prefs.backendMode == BackendMode.REMOTE_RULES_ON_FAILURE)
                            AimeSwitchRow("失败时用本地规则", "网络或服务出错时，改用离线口癖规则，而不是保留原文",
                                prefs.backendMode == BackendMode.REMOTE_RULES_ON_FAILURE) {
                                prefs.backendMode = if (it) BackendMode.REMOTE_RULES_ON_FAILURE else BackendMode.REMOTE; bump()
                            }
                    }
                }
                item {
                    AimeCard("服务商") {
                        val list = providers.list()
                        if (list.isEmpty()) Text("还没有服务商。去「模型推荐」一键添加，或手动添加。", style = MaterialTheme.typography.bodySmall)
                        list.forEach { cfg ->
                            AimeRow(cfg.name + if (providers.default?.id == cfg.id) "（默认）" else "", "${cfg.model} · ${cfg.baseUrl}",
                                onClick = { go(Page.Provider(cfg.id)) })
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton({ go(Page.Recommend) }) { Text("模型推荐") }
                            TextButton({ go(Page.Provider(null)) }) { Text("手动添加") }
                        }
                    }
                }
                item {
                    AimeCard("人格") {
                        AimeRow("人格绑定", "给每位 AI 娘单独指定服务商和模型", onClick = { go(Page.Binding) })
                        AimeSwitchRow("皮肤跟随人格", "切换人格时键盘皮肤一起换", prefs.linkSkin) { prefs.linkSkin = it; bump() }
                        val combos = prefs.savedCombos
                        AimeRow("常用混合组合", if (combos.isEmpty()) "在键盘上长按「混合」头像创建" else combos.joinToString("、") { it.name })
                        combos.forEach { c ->
                            AimeRow("  ${c.name}", c.ids.joinToString("+") { PERSONA_NAMES[it].orEmpty() }) {
                                TextButton({ prefs.removeCombo(c.name); bump() }) { Text("删除") }
                            }
                        }
                        AimeRow("导入人格包（zip）", importMsg ?: "persona.json + theme.json + 图片，无需重新安装",
                            onClick = { picker.launch(arrayOf("application/zip", "application/octet-stream")) })
                    }
                }
                item {
                    AimeCard("外观") {
                        val mode = com.kingzcheung.xime.settings.SettingsPreferences.getDarkMode(ctx)
                        Text("键盘和应用的明暗（和 CyIME「主题与外观」是同一个设置）", style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0 to "浅色", 1 to "深色", 2 to "跟随系统").forEach { (m, label) ->
                                FilterChip(mode == m, { com.kingzcheung.xime.settings.SettingsPreferences.setDarkMode(ctx, m); bump() }, { Text(label) })
                            }
                        }
                        AimeSwitchRow("立绘光效", "按键时彩虹色光沿键缝流动、按下有光晕；关掉只剩静态玻璃", prefs.artEffects) {
                            AimeController.setArtEffects(it); bump()
                        }
                        Text("立绘皮肤以人格的成人形态立绘为键盘和应用背景。套用时会关掉 CyIME 的「玻璃」效果（它会让立绘变淡），想要可以在「主题与外观」里再打开。",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                item {
                    AimeCard("自动转换") {
                        AimeSwitchRow("停顿后自动转换", "文字会发送到所选服务商；密码框和无痕输入不触发", prefs.autoConvert) {
                            prefs.autoConvert = it; if (it) prefs.autoConsentShown = true; bump()
                        }
                        Text("停顿时长：${prefs.debounceMs} ms")
                        Slider(prefs.debounceMs.toFloat(), { prefs.debounceMs = (it / 100).toLong() * 100; bump() }, valueRange = 500f..2000f, steps = 14)
                        Text("候选数量：${prefs.candidateCount}")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            (1..3).forEach { n -> FilterChip(prefs.candidateCount == n, { prefs.candidateCount = n; bump() }, { Text("$n") }) }
                        }
                        AimeRow("不自动转换的 App", "已屏蔽 ${prefs.blockedPackages.size} 个", onClick = { go(Page.Blocked) })
                        AimeSwitchRow("转换后自动替换原文", "转换完成直接替换输入框里的原文；转换条上可撤销、可点别的候选换掉", prefs.autoReplace) {
                            prefs.autoReplace = it; bump()
                        }
                    }
                }
                item {
                    AimeCard("其他") {
                        AimeRow("键盘高度与振动", "沿用 CyIME 的设置", onClick = onOpenKeyboardSettings)
                        Text("隐私：转换时，文本会发送到你选择的服务商。API Key 用系统密钥库加密保存在本机。",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}


/** 屏蔽 App：列出可启动的 App 勾选。 */
@Composable
private fun BlockedAppsScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val prefs = AimeController.prefs
    var blocked by remember { mutableStateOf(prefs.blockedPackages) }
    var apps by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) {
            val pm = ctx.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            pm.queryIntentActivities(intent, PackageManager.MATCH_ALL).map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
                .distinctBy { it.first }.filter { it.first != ctx.packageName }.sortedBy { it.second }
        }
    }
    Scaffold(topBar = { AimeTopBar("不自动转换的 App", onBack) }) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad).padding(horizontal = 16.dp)) {
            items(apps, key = { it.first }) { (pkg, label) ->
                AimeRow(label, pkg, onClick = {
                    blocked = if (pkg in blocked) blocked - pkg else blocked + pkg; prefs.blockedPackages = blocked
                }) { Checkbox(pkg in blocked, null) }
            }
        }
    }
}

internal fun openUrl(ctx: android.content.Context, url: String) {
    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

