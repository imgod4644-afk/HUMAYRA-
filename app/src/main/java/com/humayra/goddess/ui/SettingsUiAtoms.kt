package com.humayra.goddess.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.*
enum class SettingsPage(val title: String) {
    INDEX("HUMAYRA System Settings"), VOICE("Voice & Language"),
    BRAIN("AI Brain & Cloud Consent"), AVATAR("Avatar & Wardrobe"),
    OVERLAY("Overlay Companion"), PRIVACY("Permission & Privacy Center"),
    TOOLS("CyberShield, Presets & Shizuku"), DIAGNOSTICS("Diagnostics & About")
}
object STheme {
    val Bg = Color(0xFF070A12); val Card = Color(0xFF101726); val Border = Color(0xFF22304A)
    val Accent = Color(0xFF60A5FA); val Good = Color(0xFF34D399); val Warn = Color(0xFFFBBF24)
    val Danger = Color(0xFFF87171); val Sub = Color(0xFF94A3B8)
}
@Composable fun STopBar(title: String, onBack: () -> Unit, act: String? = null, onAct: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().background(STheme.Card).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = onBack) { Text("←", color = STheme.Accent, fontSize = 18.sp) }
        Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        if (act != null) TextButton(onClick = onAct) { Text(act, color = STheme.Good, fontWeight = FontWeight.Bold) }
    }
}
@Composable fun SCard(title: String, sub: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().background(STheme.Card, RoundedCornerShape(14.dp)).border(1.dp, STheme.Border, RoundedCornerShape(14.dp)).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, color = STheme.Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        if (!sub.isNullOrBlank()) Text(sub, color = STheme.Sub, fontSize = 12.sp)
        content()
    }
}
@Composable fun SCatRow(icon: String, title: String, sub: String, badge: String? = null, bc: Color = STheme.Accent, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().background(STheme.Card, RoundedCornerShape(14.dp)).border(1.dp, STheme.Border, RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(icon, fontSize = 22.sp, modifier = Modifier.padding(end = 12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(sub, color = STheme.Sub, fontSize = 12.sp)
        }
        if (badge != null) Text(badge, color = bc, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = 6.dp))
        Text("›", color = STheme.Sub, fontSize = 20.sp)
    }
}
@Composable fun SToggle(label: String, sub: String? = null, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(label, color = Color.White, fontSize = 14.sp)
            if (!sub.isNullOrBlank()) Text(sub, color = STheme.Sub, fontSize = 11.sp)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
@Composable fun SChips(label: String, options: List<String>, sel: String, onSel: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, color = STheme.Sub, fontSize = 12.sp)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { o -> FilterChip(selected = o.equals(sel, true), onClick = { onSel(o) }, label = { Text(o, fontSize = 12.sp) }) }
        }
    }
}
@Composable fun SSlider(label: String, v: Float, r: ClosedFloatingPointRange<Float>, fmt: (Float) -> String, onCh: (Float) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = Color.White, fontSize = 13.sp); Text(fmt(v), color = STheme.Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Slider(value = v.coerceIn(r.start, r.endInclusive), onValueChange = onCh, valueRange = r)
    }
}
@Composable fun SInput(label: String, value: String, secret: Boolean = false, onCh: (String) -> Unit) {
    OutlinedTextField(value = value, onValueChange = onCh, label = { Text(label, fontSize = 12.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth(), visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None)
}
@Composable fun SBtn(text: String, primary: Boolean = false, danger: Boolean = false, onClick: () -> Unit) {
    val bg = if (danger) STheme.Danger.copy(0.22f) else if (primary) STheme.Accent else STheme.Border
    val fg = if (danger) STheme.Danger else if (primary) STheme.Bg else Color.White
    Button(onClick, Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(bg, fg), shape = RoundedCornerShape(12.dp)) {
        Text(text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}
