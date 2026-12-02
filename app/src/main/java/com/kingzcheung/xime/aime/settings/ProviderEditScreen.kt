package com.kingzcheung.xime.aime.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.kingzcheung.xime.aime.backend.BackendException
import com.kingzcheung.xime.aime.backend.InsecureUrlException
import com.kingzcheung.xime.aime.backend.Protocol
import com.kingzcheung.xime.aime.backend.ProviderConfig
import com.kingzcheung.xime.aime.backend.UrlPolicy
import com.kingzcheung.xime.aime.provider.ProviderPresets
import com.kingzcheung.xime.aime.service.AimeController
import kotlinx.coroutines.launch

/** 服务商编辑：协议、Base URL、Key（掩码，不回显）、模型下拉（拉取失败可手填）、测试连接。 */
@Composable
internal fun ProviderEditScreen(id: String?, presetId: String?, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val store = AimeController.providers
    val existing = remember(id) { id?.let(store::get) }
    val preset = remember(presetId) { ProviderPresets.all.firstOrNull { it.id == presetId } }
    var name by remember { mutableStateOf(existing?.name ?: preset?.name ?: "") }
    var protocol by remember { mutableStateOf(existing?.protocol ?: preset?.protocol ?: Protocol.OPENAI) }
    var baseUrl by remember { mutableStateOf(existing?.baseUrl ?: preset?.baseUrl ?: "") }
    var key by remember { mutableStateOf("") }  // 已保存的 Key 从不回显；留空表示不修改
    var model by remember { mutableStateOf(existing?.model ?: preset?.recommendedModel ?: "") }
    var models by remember { mutableStateOf<List<String>>(emptyList()) }
    var menu by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun current(): ProviderConfig? {
        val k = key.trim().ifEmpty { existing?.apiKey.orEmpty() }
        val u = baseUrl.trim().trimEnd('/')
        if (u.isEmpty()) { status = "请填写 Base URL"; return null }
        try { UrlPolicy.check(u) } catch (e: InsecureUrlException) { status = e.message; return null }
        if (k.isEmpty() && !u.contains("localhost") && !u.contains("192.168.")) { status = "请填写 API Key"; return null }
        val newId = existing?.id ?: preset?.id?.let { pid -> if (store.get(pid) == null) pid else "$pid-${System.currentTimeMillis() % 10000}" }
            ?: "p${System.currentTimeMillis() % 1000000}"
        return ProviderConfig(newId, name.ifBlank { u }, protocol, u, k, model.trim(), existing?.extraBody ?: preset?.extraBody)
    }

    fun fetchModels() {
        val cfg = current() ?: return
        busy = true; status = "正在拉取模型列表…"
        scope.launch {
            status = try {
                models = AimeController.backend.listModels(cfg)
                if (model.isBlank() && models.isNotEmpty()) model = models.first()
                "拉到 ${models.size} 个模型"
            } catch (e: BackendException) { "拉取失败，可手动填写模型名（${e.message?.take(60)}）" }
            busy = false
        }
    }

    // 从推荐卡「一键添加」进来：填好 Key 后自动拉一次。
    LaunchedEffect(Unit) { if (existing != null && models.isEmpty()) fetchModels() }

    Scaffold(topBar = { AimeTopBar(if (existing == null) "添加服务商" else "编辑服务商", onBack) }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("名称") }, singleLine = true)
            Text("协议", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(Protocol.OPENAI to "OpenAI 兼容", Protocol.ANTHROPIC to "Anthropic", Protocol.GEMINI to "Gemini").forEach { (p, l) ->
                    FilterChip(protocol == p, { protocol = p }, { Text(l) })
                }
            }
            OutlinedTextField(baseUrl, { baseUrl = it }, Modifier.fillMaxWidth(), label = { Text("Base URL") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri))
            OutlinedTextField(key, { key = it }, Modifier.fillMaxWidth(), singleLine = true,
                label = { Text("API Key") },
                placeholder = { Text(if (existing != null) "已保存（不显示），留空则不修改" else "粘贴你的 Key") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    OutlinedTextField(model, { model = it }, Modifier.fillMaxWidth(), label = { Text("模型") }, singleLine = true)
                    DropdownMenu(menu, { menu = false }) {
                        models.forEach { m -> DropdownMenuItem({ Text(m) }, { model = m; menu = false }) }
                    }
                }
                OutlinedButton({ if (models.isEmpty()) fetchModels() else menu = true }, enabled = !busy) {
                    Text(if (models.isEmpty()) "拉取模型" else "选择")
                }
            }
            preset?.let { Text("推荐：${it.recommendedModel} · ${it.reason}", style = MaterialTheme.typography.bodySmall) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({
                    val cfg = current() ?: return@OutlinedButton
                    busy = true; status = "测试中：「${AimeController.SAMPLE}」"
                    scope.launch {
                        val (ms, out) = AimeController.testProvider(cfg)
                        status = "${ms} ms → $out"; busy = false
                    }
                }, enabled = !busy && model.isNotBlank()) { Text("测试连接") }
                Button({
                    val cfg = current() ?: return@Button
                    if (cfg.model.isBlank()) { status = "请选择或填写模型"; return@Button }
                    store.upsert(cfg)
                    if (store.defaultId == null) store.defaultId = cfg.id
                    onBack()
                }, enabled = !busy) { Text("保存") }
            }
            existing?.let { e ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton({ store.defaultId = e.id; status = "已设为默认" }) { Text("设为默认") }
                    TextButton({ store.remove(e.id); onBack() }) { Text("删除") }
                }
            }
            preset?.let { p -> TextButton({ openUrl(ctx, p.applyUrl) }) { Text("去申请 Key") } }
            status?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
    }
}
