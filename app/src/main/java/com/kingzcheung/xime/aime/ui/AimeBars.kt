package com.kingzcheung.xime.aime.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import com.kingzcheung.xime.aime.engine.TransformState
import com.kingzcheung.xime.aime.prefs.SavedCombo
import com.kingzcheung.xime.aime.service.AimeController
import com.kingzcheung.xime.aime.service.AimeController.Panel
import com.kingzcheung.xime.aime.theme.AimePalette
import com.kingzcheung.xime.aime.theme.AimeThemeLoader
import com.kingzcheung.xime.aime.theme.comboSkin
import com.kingzcheung.xime.settings.SettingsPreferences

private val NAMES = mapOf("claude" to "Claude", "gpt" to "防御龙", "gemini" to "极其猫", "deepseek" to "鱼八股",
    "grok" to "Grok", "doubao" to "豆包", "chaos" to "混合")

private data class BarColors(val bg: Color, val chip: Color, val text: Color, val accent: Color, val onAccent: Color)

@Composable
private fun barColors(): BarColors {
    val dark = isSystemInDarkTheme()
    val t = AimeThemeLoader.themes[AimeController.persona.value]
    val p: AimePalette? = t?.let { if (dark) it.dark else it.light }
    return if (p != null) BarColors(p.keyboardBg, p.keyBg, p.keyText, t.primary, p.specialKeyText)
    else if (dark) BarColors(Color(0xFF1C1B1F), Color(0xFF2B2930), Color(0xFFE6E1E5), Color(0xFF8A6FD1), Color.White)
    else BarColors(Color(0xFFF3F0F7), Color.White, Color(0xFF1C1B1F), Color(0xFF8A6FD1), Color.White)
}

@Composable
private fun rememberFeedback(): () -> Unit {
    val haptic = LocalHapticFeedback.current
    val ctx = LocalContext.current
    return remember { { if (SettingsPreferences.isVibrationEnabled(ctx)) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } }
}

/** 候选栏上方的两条：转换结果条（有结果时）+ 人格条。工具栏「AI娘」按钮切换显隐。 */
@Composable
fun AimeBars() {
    if (!AimeController.barVisible.value) return
    val c = barColors()
    Column(Modifier.fillMaxWidth().background(c.bg)) {
        TransformBar(c)
        when (AimeController.panel.value) {
            Panel.MIX -> MixComboSheet(c)
            Panel.CONSENT -> ConsentPanel(c)
            Panel.NONE -> PersonaBar(c)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PersonaBar(c: BarColors) {
    val feedback = rememberFeedback()
    val current = AimeController.persona.value
    Row(Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            for (id in AimeController.personaIds.value) {
                val selected = id == current
                Box(Modifier.size(38.dp).combinedClickable(
                    onClick = { feedback(); AimeController.selectPersona(id) },
                    onLongClick = if (id == "chaos") ({ feedback(); AimeController.panel.value = Panel.MIX }) else null,
                ), contentAlignment = Alignment.Center) {
                    Avatar(id, 34, selected, c)
                }
            }
        }
        Spacer(Modifier.width(4.dp))
        Pill(if (AimeController.autoConvert.value) "自动 ●" else "自动 ○", AimeController.autoConvert.value, c) {
            feedback(); AimeController.requestAuto(!AimeController.autoConvert.value)
        }
        Spacer(Modifier.width(6.dp))
        Pill("转换", true, c) { feedback(); AimeController.convert(manual = true) }
    }
}

@Composable
private fun Avatar(id: String, sizeDp: Int, selected: Boolean, c: BarColors) {
    val img = AimeImages.rememberImage(AimeImages.avatar(id))
    val ring = if (id == "chaos") AimeController.mixIds.value.mapNotNull { AimeThemeLoader.themes[it]?.primary } else emptyList()
    Box(Modifier.size(sizeDp.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size((sizeDp - 6).dp).clip(CircleShape).background(c.chip).alpha(if (selected) 1f else 0.72f)) {
            if (img != null) Image(img, NAMES[id], Modifier.size((sizeDp - 6).dp))
            else Text((NAMES[id] ?: id).take(1), Modifier.align(Alignment.Center), color = c.text, fontSize = 13.sp)
        }
        Canvas(Modifier.size(sizeDp.dp)) {
            val w = 2.5.dp.toPx()
            val inset = Offset(w / 2, w / 2); val sz = Size(size.width - w, size.height - w)
            if (ring.size >= 2) {
                val sweep = 360f / ring.size
                ring.forEachIndexed { i, col -> drawArc(col.copy(alpha = if (selected) 1f else 0.6f), -90f + i * sweep, sweep - 4f, false, inset, sz, style = Stroke(w)) }
            } else if (selected) drawArc(c.accent, 0f, 360f, false, inset, sz, style = Stroke(w))
        }
    }
}

@Composable
private fun Pill(label: String, on: Boolean, c: BarColors, onClick: () -> Unit) {
    Box(Modifier.clip(RoundedCornerShape(16.dp)).background(if (on) c.accent else c.chip)
        .border(1.dp, c.accent, RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 6.dp)) {
        Text(label, color = if (on) c.onAccent else c.text, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

/** §6.3 五种状态：隐藏 / 思考中 / 结果 / 结果已过时 / 失败。 */
@Composable
private fun TransformBar(c: BarColors) {
    val state by AimeController.engine.state.collectAsState()
    val notice = AimeController.notice.value
    val pid = AimeController.persona.value
    val visible = state !is TransformState.Idle || notice != null
    AnimatedVisibility(visible, enter = fadeIn(tween(200)), exit = fadeOut(tween(150))) {
        val feedback = rememberFeedback()
        Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            val mood = when (state) { is TransformState.Loading -> "thinking"; is TransformState.Failed -> "error"; else -> "idle" }
            AimeImages.rememberImage(AimeImages.chibi(pid, mood))?.let { Image(it, null, Modifier.size(44.dp)) }
            Spacer(Modifier.width(4.dp))
            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                when (val s = state) {
                    is TransformState.Loading -> Text("${NAMES[pid] ?: pid}正在换腔调…", color = c.text, fontSize = 14.sp)
                    is TransformState.Done -> {
                        if (AimeController.stale.value) Tag("旧", c)
                        s.result.candidates.forEach { cand ->
                            Box(Modifier.clip(RoundedCornerShape(10.dp)).background(c.chip).border(1.dp, c.accent.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                                .clickable { feedback(); AimeController.pick(cand) }.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                Text(cand, color = c.text, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    is TransformState.Failed -> Text("没转成：${shortError(s.result.error)}（原文未改动）", color = c.text, fontSize = 13.sp)
                    TransformState.Idle -> {}
                }
                notice?.let { Text(it, color = c.accent, fontSize = 13.sp) }
            }
            IconText("↻", c) { feedback(); AimeController.convert(manual = true) }
            IconText("✕", c) { feedback(); AimeController.dismiss() }
        }
    }
}

private fun shortError(e: String?): String = when {
    e == null -> "未知原因"
    e.contains("未配置") -> "还没添加服务商，去设置 › AI 娘"
    e.startsWith("HTTP 401") || e.startsWith("HTTP 403") -> "Key 无效"
    e.startsWith("HTTP 429") -> "请求太频繁"
    e.contains("Timeout", true) || e.contains("timed out", true) -> "超时"
    e.contains("response-style") -> "模型在回答而不是改写"
    else -> e.take(60)
}

@Composable
private fun Tag(label: String, c: BarColors) {
    Box(Modifier.clip(RoundedCornerShape(6.dp)).background(c.accent).padding(horizontal = 6.dp, vertical = 2.dp)) {
        Text(label, color = c.onAccent, fontSize = 11.sp)
    }
}

@Composable
private fun IconText(label: String, c: BarColors, onClick: () -> Unit) {
    Box(Modifier.size(36.dp).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(label, color = c.text, fontSize = 18.sp)
    }
}

/** 混合组合：6 头像多选，≥2 才能确认；顶部 3 个常用组合；底部实时组合皮肤预览。 */
@Composable
private fun MixComboSheet(c: BarColors) {
    val feedback = rememberFeedback()
    val picked = remember { mutableStateListOf<String>().apply { addAll(AimeController.mixIds.value) } }
    val members = AimeController.ORDER.dropLast(1)
    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text("常用", color = c.text, fontSize = 12.sp)
            AimeController.prefs.savedCombos.forEach { combo ->
                Pill(combo.name, false, c) { feedback(); picked.clear(); picked.addAll(combo.ids) }
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            members.forEach { id ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable {
                    feedback(); if (id in picked) picked.remove(id) else picked.add(id)
                }) {
                    Avatar(id, 40, id in picked, c)
                    Text(NAMES[id].orEmpty(), color = c.text, fontSize = 11.sp)
                }
            }
        }
        val themes = picked.mapNotNull { AimeThemeLoader.themes[it] }
        if (themes.size >= 2) {
            val skin = comboSkin(themes)
            Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(Brush.horizontalGradient(skin.gradient)))
        } else Text("至少选 2 位", color = c.accent, fontSize = 12.sp)
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            Pill("取消", false, c) { AimeController.panel.value = Panel.NONE }
            Spacer(Modifier.width(6.dp))
            if (picked.size >= 2) {
                Pill("存为常用", false, c) {
                    feedback()
                    AimeController.prefs.saveCombo(SavedCombo(picked.joinToString("") { NAMES[it].orEmpty().take(2) }, picked.toList()))
                }
                Spacer(Modifier.width(6.dp))
                Pill("确定", true, c) { feedback(); AimeController.setMix(picked.toList()) }
            }
        }
    }
}

@Composable
private fun ConsentPanel(c: BarColors) {
    Column(Modifier.fillMaxWidth().padding(10.dp)) {
        Text("开启自动转换后，每次停顿时会把当前输入框里的文字发送到你选择的服务商。密码框、无痕输入和屏蔽的 App 不会触发。",
            color = c.text, fontSize = 13.sp)
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.End) {
            Pill("取消", false, c) { AimeController.panel.value = Panel.NONE }
            Spacer(Modifier.width(6.dp))
            Pill("同意并开启", true, c) { AimeController.confirmConsent() }
        }
    }
}
