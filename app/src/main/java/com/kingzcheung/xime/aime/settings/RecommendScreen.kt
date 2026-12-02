package com.kingzcheung.xime.aime.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kingzcheung.xime.aime.provider.Lineage
import com.kingzcheung.xime.aime.provider.ProviderPreset
import com.kingzcheung.xime.aime.provider.ProviderPresets
import com.kingzcheung.xime.aime.ui.AimeImages
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class CardLook(val main: Color, val bg: Brush, val text: Color, val sub: Color)

private val MIX5 = listOf(Color(0xFFE8915C), Color(0xFF7C6BA8), Color(0xFFC77FD8), Color(0xFF7A9BC4), Color(0xFFC9A227))

private fun look(l: Lineage): CardLook = when (l) {
    Lineage.ANTHROPIC -> CardLook(Color(0xFFE8915C), Brush.linearGradient(listOf(Color(0xFFFFF8EF), Color(0xFFF6E6D6))), Color(0xFF4A2412), Color(0xFF7A4A30))
    Lineage.OPENAI -> CardLook(Color(0xFF7C6BA8), Brush.linearGradient(listOf(Color(0xFFF4F2F8), Color(0xFFE9E6F0))), Color(0xFF1E1A26), Color(0xFF4B3D78))
    Lineage.GOOGLE -> CardLook(Color(0xFFC77FD8), Brush.linearGradient(listOf(Color.White, Color(0xFFF3E6F8))), Color(0xFF3D2150), Color(0xFF6D4677))
    Lineage.DEEPSEEK -> CardLook(Color(0xFF7A9BC4), Brush.linearGradient(listOf(Color(0xFF2B3F6B), Color(0xFF1B2A4A))), Color.White, Color(0xFFCCD8EA))
    Lineage.XAI -> CardLook(Color(0xFFD4AF37), Brush.linearGradient(listOf(Color(0xFF1A1608), Color.Black)), Color(0xFFD4AF37), Color(0xFFBFA65A))
    Lineage.SEED -> CardLook(Color(0xFF6B7BEF), Brush.linearGradient(listOf(Color.White, Color(0xFFE8ECFB))), Color(0xFF1F2A6B), Color(0xFF4452C8))
    Lineage.MIXED -> CardLook(Color(0xFF8A6FD1), Brush.linearGradient(MIX5.map { it.copy(alpha = 0.22f) }), Color(0xFF2A1F3D), Color(0xFF5B3FA8))
}

/** 模型推荐页（spec §6.4-3）：页头 Q 版横幅；卡片按血缘配色与装饰。 */
@Composable
internal fun RecommendScreen(onBack: () -> Unit, onAdd: (presetId: String) -> Unit) {
    val ctx = LocalContext.current
    Scaffold(topBar = { AimeTopBar("模型推荐", onBack) }) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                AimeImages.rememberImage("aime/providers/banner.webp")?.let {
                    Image(it, "AI 娘们", Modifier.fillMaxWidth().height(140.dp).padding(horizontal = 16.dp).clip(RoundedCornerShape(16.dp)),
                        contentScale = ContentScale.Crop)
                }
                Text("排序依据 2026-12 实测：DeepSeek flash 关闭思考，98% 成功，中位 2.2 秒。", Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                    fontSize = 12.sp, color = Color.Gray)
            }
            items(ProviderPresets.all, key = { it.id }) { p -> PresetCard(p, onApply = { openUrl(ctx, p.applyUrl) }, onAdd = { onAdd(p.id) }) }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun PresetCard(p: ProviderPreset, onApply: () -> Unit, onAdd: () -> Unit) {
    val lk = look(p.lineage)
    val shape = RoundedCornerShape(18.dp)
    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(shape).background(lk.bg)
        .border(if (p.lineage == Lineage.OPENAI || p.lineage == Lineage.XAI) 1.5.dp else 0.dp, lk.main, shape)) {
        Canvas(Modifier.matchParentSize()) { decorate(p.lineage, lk.main) }
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val avatar = p.avatarAsset?.let { AimeImages.rememberImage(it) }
                    ?: p.recommendFor.firstOrNull()?.takeIf { it in PERSONA_NAMES }?.let { AimeImages.rememberImage(AimeImages.avatar(it)) }
                Box(Modifier.size(40.dp).clip(CircleShape).background(lk.main.copy(alpha = 0.25f)), contentAlignment = Alignment.Center) {
                    if (avatar != null) Image(avatar, null, Modifier.size(40.dp)) else Text(p.name.take(1), color = lk.text, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(p.name, color = lk.text, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text(p.recommendedModel, color = lk.sub, fontSize = 12.sp)
                }
                NumberDot(ProviderPresets.all.indexOf(p) + 1, lk)
            }
            Spacer(Modifier.height(6.dp))
            Text(p.reason, color = lk.text, fontSize = 14.sp)
            Text("推荐给：" + p.recommendFor.joinToString("、") { PERSONA_NAMES[it] ?: it }, color = lk.sub, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onApply, shape = RoundedCornerShape(50), colors = ButtonDefaults.buttonColors(containerColor = lk.main,
                    contentColor = if (p.lineage == Lineage.XAI) Color.Black else Color.White)) { Text("去申请 Key") }
                OutlinedButton(onAdd, shape = RoundedCornerShape(50)) { Text("一键添加", color = lk.text) }
            }
        }
    }
}

@Composable
private fun NumberDot(n: Int, lk: CardLook) {
    Box(Modifier.size(24.dp).clip(CircleShape).background(lk.main), contentAlignment = Alignment.Center) {
        Text("$n", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

/** 各血缘的角标装饰：雏菊 / 龙角 / 猫耳 + 四角星 / 蕾丝 / 蝙蝠翼 / 工牌 / 五色条。 */
private fun DrawScope.decorate(l: Lineage, c: Color) {
    val w = size.width; val h = size.height
    when (l) {
        Lineage.ANTHROPIC -> { // 右上角雏菊
            val ctr = Offset(w - 26.dp.toPx(), 22.dp.toPx()); val r = 9.dp.toPx()
            for (i in 0 until 8) { val a = 2 * PI * i / 8; drawCircle(Color.White, r * 0.5f, Offset(ctr.x + cos(a).toFloat() * r, ctr.y + sin(a).toFloat() * r)) }
            drawCircle(c, r * 0.55f, ctr)
        }
        Lineage.OPENAI -> { // 龙角
            for (x in listOf(w - 60.dp.toPx(), w - 36.dp.toPx())) {
                drawPath(Path().apply { moveTo(x, 18.dp.toPx()); quadraticTo(x + 4.dp.toPx(), 0f, x + 14.dp.toPx(), 2.dp.toPx()); lineTo(x + 8.dp.toPx(), 18.dp.toPx()); close() }, c.copy(alpha = 0.5f))
            }
        }
        Lineage.GOOGLE -> { // 猫耳 + 四角星
            for (x in listOf(w - 64.dp.toPx(), w - 36.dp.toPx()))
                drawPath(Path().apply { moveTo(x, 16.dp.toPx()); lineTo(x + 8.dp.toPx(), 0f); lineTo(x + 16.dp.toPx(), 16.dp.toPx()); close() }, c.copy(alpha = 0.45f))
            star(Offset(w - 22.dp.toPx(), h - 22.dp.toPx()), 9.dp.toPx(), c)
        }
        Lineage.DEEPSEEK -> { // 底边蕾丝
            val r = 5.dp.toPx(); var x = r
            while (x < w) { drawCircle(Color.White.copy(alpha = 0.18f), r, Offset(x, h)); x += r * 2.2f }
        }
        Lineage.XAI -> { // 蝙蝠翼
            val y = 14.dp.toPx(); val x0 = w - 70.dp.toPx()
            drawPath(Path().apply {
                moveTo(x0, y); quadraticTo(x0 + 15.dp.toPx(), 0f, x0 + 30.dp.toPx(), y); quadraticTo(x0 + 45.dp.toPx(), 0f, x0 + 60.dp.toPx(), y)
                lineTo(x0 + 50.dp.toPx(), y + 6.dp.toPx()); lineTo(x0 + 30.dp.toPx(), y + 2.dp.toPx()); lineTo(x0 + 10.dp.toPx(), y + 6.dp.toPx()); close()
            }, c.copy(alpha = 0.6f))
        }
        Lineage.SEED -> drawRoundRect(c.copy(alpha = 0.35f), Offset(w - 44.dp.toPx(), 10.dp.toPx()), androidx.compose.ui.geometry.Size(26.dp.toPx(), 16.dp.toPx()),
            androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()), style = Stroke(1.5.dp.toPx()))
        Lineage.MIXED -> MIX5.forEachIndexed { i, col ->
            drawRect(col, Offset(w * i / 5f, h - 4.dp.toPx()), androidx.compose.ui.geometry.Size(w / 5f, 4.dp.toPx()))
        }
    }
}

private fun DrawScope.star(c: Offset, r: Float, color: Color) {
    val p = Path().apply {
        moveTo(c.x, c.y - r); quadraticTo(c.x, c.y, c.x + r, c.y); quadraticTo(c.x, c.y, c.x, c.y + r)
        quadraticTo(c.x, c.y, c.x - r, c.y); quadraticTo(c.x, c.y, c.x, c.y - r); close()
    }
    drawPath(p, color)
}
