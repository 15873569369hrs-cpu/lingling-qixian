package com.kingzcheung.xime.aime.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kingzcheung.xime.aime.backend.BackendException
import com.kingzcheung.xime.aime.service.AimeController
import kotlinx.coroutines.launch

/** 人格绑定：每位 AI 娘单独选服务商与模型；默认跟随全局。 */
@Composable
internal fun PersonaBindingScreen(onBack: () -> Unit) {
    val prefs = AimeController.prefs
    val providers = remember { AimeController.providers.list() }
    var binding by remember { mutableStateOf(prefs.personaBinding) }
    val scope = rememberCoroutineScope()
    fun save(b: Map<String, Pair<String, String>>) { binding = b; prefs.personaBinding = b }

    Scaffold(topBar = { AimeTopBar("人格绑定", onBack) }) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad)) {
            items(PERSONA_NAMES.keys.toList(), key = { it }) { pid ->
                val bind = binding[pid]
                var provMenu by remember { mutableStateOf(false) }
                var modelMenu by remember { mutableStateOf(false) }
                var models by remember { mutableStateOf<List<String>>(emptyList()) }
                var msg by remember { mutableStateOf<String?>(null) }
                AimeCard(PERSONA_NAMES[pid]) {
                    val prov = bind?.let { b -> providers.firstOrNull { it.id == b.first } }
                    Text(if (prov == null) "跟随全局默认" else "${prov.name} · ${bind.second}", style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column {
                            OutlinedButton({ provMenu = true }) { Text("服务商") }
                            DropdownMenu(provMenu, { provMenu = false }) {
                                DropdownMenuItem({ Text("跟随全局") }, { save(binding - pid); provMenu = false })
                                providers.forEach { p -> DropdownMenuItem({ Text(p.name) }, { save(binding + (pid to (p.id to p.model))); provMenu = false }) }
                            }
                        }
                        if (prov != null) Column {
                            OutlinedButton({
                                scope.launch {
                                    msg = try { models = AimeController.backend.listModels(prov); modelMenu = true; null }
                                    catch (e: BackendException) { "拉取失败" }
                                }
                            }) { Text("模型") }
                            DropdownMenu(modelMenu, { modelMenu = false }) {
                                models.forEach { m -> DropdownMenuItem({ Text(m) }, { save(binding + (pid to (prov.id to m))); modelMenu = false }) }
                            }
                        }
                        if (bind != null) TextButton({ save(binding - pid) }) { Text("重置") }
                    }
                    msg?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
    }
}

