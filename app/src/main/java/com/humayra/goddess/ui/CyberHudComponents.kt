package com.humayra.goddess.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
object Cyber {
    val Bg = Color(0xFF040714)
    val Panel = Color(0xCC090E22)
    val Cyan = Color(0xFF38BDF8)
    val Violet = Color(0xFFA855F7)
    val Pink = Color(0xFFEC4899)
    val Good = Color(0xFF34D399)
    val Warn = Color(0xFFFBBF24)
    val Danger = Color(0xFFF87171)
    val Sub = Color(0xFF94A3B8)
}
@Composable
fun rememberChamfer(cut: Dp = 11.dp): GenericShape {
    val px = with(LocalDensity.current) { cut.toPx() }
    return remember(px) {
        GenericShape { s, _ ->
            val c = minOf(px, s.width * 0.25f, s.height * 0.25f)
            moveTo(c, 0f); lineTo(s.width - c, 0f); lineTo(s.width, c); lineTo(s.width, s.height - c)
            lineTo(s.width - c, s.height); lineTo(c, s.height); lineTo(0f, s.height - c); lineTo(0f, c); close()
        }
    }
}
@Composable
fun CyberPanel(
    modifier: Modifier = Modifier,
    cut: Dp = 11.dp,
    bg: Color = Cyber.Panel,
    glow: List<Color> = listOf(Cyber.Cyan, Cyber.Violet),
    content: @Composable ColumnScope.() -> Unit
) {
    val shp = rememberChamfer(cut)
    Column(
        modifier.background(bg, shp).border(1.3.dp, Brush.linearGradient(glow), shp).padding(10.dp),
        content = content
    )
}
@Composable
fun CyberBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize()) {
        drawRect(Brush.verticalGradient(listOf(Color(0xFF030510), Color(0xFF0C0726), Color(0xFF040817))))
        drawCircle(Brush.radialGradient(listOf(Cyber.Violet.copy(0.24f), Color.Transparent), Offset(size.width * 0.5f, size.height * 0.35f), size.width * 0.65f), size.width * 0.65f, Offset(size.width * 0.5f, size.height * 0.35f))
        val pts = listOf(0.12f to 0.14f, 0.85f to 0.18f, 0.28f to 0.28f, 0.74f to 0.31f, 0.16f to 0.45f, 0.88f to 0.52f, 0.42f to 0.12f, 0.63f to 0.22f)
        pts.forEachIndexed { idx, (px, py) -> drawCircle(if (idx % 2 == 0) Cyber.Cyan.copy(0.45f) else Cyber.Violet.copy(0.45f), if (idx % 2 == 0) 2.5f else 1.8f, Offset(size.width * px, size.height * py)) }
        val pw = size.width * 0.72f; val ph = size.height * 0.08f
        val pt = Offset((size.width - pw) * 0.5f, size.height * 0.76f)
        drawOval(Brush.horizontalGradient(listOf(Cyber.Cyan.copy(0.75f), Cyber.Violet.copy(0.85f), Cyber.Cyan.copy(0.75f))), pt, Size(pw, ph), style = Stroke(3.5f))
        drawOval(Cyber.Cyan.copy(0.16f), Offset(pt.x + pw * 0.1f, pt.y + ph * 0.15f), Size(pw * 0.8f, ph * 0.7f))
    }
}
@Composable
fun CyberVoiceOrb(state: String, reply: String, onTapOrb: () -> Unit, onClose: () -> Unit) {
    val inf = rememberInfiniteTransition(label = "orb")
    val pulse by inf.animateFloat(1f, 1.12f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse), label = "p")
    val wave by inf.animateFloat(0.3f, 1f, infiniteRepeatable(tween(520, easing = LinearEasing), RepeatMode.Reverse), label = "w")
    Box(Modifier.fillMaxSize().background(Color(0xEA040714)).clickable(onClick = onTapOrb)) {
        Column(Modifier.align(Alignment.Center).padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size((140 * pulse).dp).background(Brush.radialGradient(listOf(Cyber.Violet.copy(0.32f), Color.Transparent)), CircleShape).border(2.5.dp, Brush.sweepGradient(listOf(Cyber.Cyan, Cyber.Violet, Cyber.Pink, Cyber.Cyan)), CircleShape), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("JARVIS", color = Cyber.Cyan, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(state, color = Color.White, fontSize = 12.sp)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf(0.4f, 0.8f, 1f, 0.65f, 0.9f, 0.5f, 0.75f).forEachIndexed { i, h ->
                    val bh = (12 + 26 * h * (if (i % 2 == 0) wave else 1.3f - wave)).dp
                    Box(Modifier.width(4.dp).height(bh).background(if (i % 2 == 0) Cyber.Cyan else Cyber.Violet, RoundedCornerShape(3.dp)))
                }
            }
            if (reply.isNotBlank()) CyberPanel(Modifier.fillMaxWidth()) { Text(reply, color = Color.White, fontSize = 13.sp) }
            CyberPanel(Modifier.fillMaxWidth().clickable(onClick = onClose), glow = listOf(Cyber.Danger, Cyber.Pink)) {
                Text("End Voice Session", color = Cyber.Danger, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.CenterHorizontally))
            }
        }
    }
}
            if (reply.isNotBlank()) CyberPanel(Modifier.fillMaxWidth()) { Text(reply, color = Color.White, fontSize = 13.sp) }
            CyberPanel(Modifier.fillMaxWidth().clickable(onClick = onClose), glow = listOf(Cyber.Danger, Cyber.Pink)) {
                Text("End Voice Session", color = Cyber.Danger, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.CenterHorizontally))
            }
        }
    }
}
