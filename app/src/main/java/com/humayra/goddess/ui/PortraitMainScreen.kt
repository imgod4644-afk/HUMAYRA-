package com.humayra.goddess.ui

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.humayra.goddess.ai.PrivacyVoiceGuard
import com.humayra.goddess.avatar.*
import java.io.File

data class PortraitUiState(
    val name: String = "HUMAYRA", val masterOn: Boolean = true, val status: String = "Idle",
    val health: String = "--%•--°C", val langBadge: String = "AUTO/BANGLA", val caption: String = "",
    val logs: String = "", val history: List<String> = emptyList(), val voiceWarn: String? = null,
    val confirmLbl: String? = null, val muted: Boolean = false, val keepOn: Boolean = false,
    val orbOpen: Boolean = false, val orbState: String = "Tap Mic", val orbReply: String = "",
    val wallPath: String = "", val appLockOn: Boolean = false
)

@Composable
fun PortraitMainScreen(
    ctx: Context, ui: PortraitUiState, ctrl: FilamentAvatarController,
    onMaster: () -> Unit, onMute: () -> Unit, onLock: () -> Unit, onDoctor: () -> Unit,
    onSettings: () -> Unit, onImport3d: () -> Unit, onDlSample: () -> Unit, onTools: () -> Unit,
    onMic: () -> Unit, onOrb: () -> Unit, onOrbClose: () -> Unit, onSend: (String) -> Unit,
    onConfirmOk: () -> Unit, onConfirmNo: () -> Unit, onDismissCap: () -> Unit
) {
    val st by ctrl.status.collectAsStateWithLifecycle()
    var input by remember { mutableStateOf("") }
    var showRig by remember { mutableStateOf(false) }
    var showHist by remember { mutableStateOf(false) }
    val wallBmp = remember(ui.wallPath) { File(ui.wallPath).takeIf { it.exists() }?.let { runCatching { BitmapFactory.decodeFile(it.absolutePath) }.getOrNull() } }
    val store = remember { MotionPresetStore(ctx) }
    var poses by remember { mutableStateOf(store.list()) }
    var newPose by remember { mutableStateOf("") }
    MaterialTheme(colorScheme = darkColorScheme(background = STheme.Bg, surface = STheme.Card, primary = STheme.Accent)) {
        Box(Modifier.fillMaxSize().background(STheme.Bg)) {
            if (wallBmp != null) Image(wallBmp.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alpha = 0.42f)
            FilamentAvatarBox(ctrl, Modifier.fillMaxSize())
            if (!st.loaded) {
                Column(
                    Modifier.align(Alignment.TopCenter).padding(top = 74.dp, start = 20.dp, end = 20.dp).background(Color(0xD9101726), RoundedCornerShape(18.dp))
                        .border(1.dp, STheme.Border, RoundedCornerShape(18.dp)).padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("🧊 3D Portrait Stage", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text(st.error ?: st.detail, color = if (st.error != null) STheme.Danger else STheme.Sub, fontSize = 12.sp)
                    SBtn("Import .glb / .gltf / .vrm", true, onClick = onImport3d)
                    SBtn("Download Technical Rig Sample", onClick = onDlSample)
                }
            }
            Column(Modifier.fillMaxSize().systemBarsPadding().imePadding().padding(10.dp)) {
                Row(
                    Modifier.fillMaxWidth().background(Color(0xB80B101D), RoundedCornerShape(16.dp))
                        .border(1.dp, STheme.Border, RoundedCornerShape(16.dp)).padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("${ui.name} • ${ui.health}", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onDoctor))
                        Text("${ui.status} • ${ui.langBadge}", color = STheme.Accent, fontSize = 11.sp, maxLines = 1)
                    }
                    TextButton(onClick = onMaster) { Text(if (ui.masterOn) "ON" else "OFF", color = if (ui.masterOn) STheme.Good else STheme.Danger, fontWeight = FontWeight.Bold) }
                    TextButton(onClick = onMute) { Text(if (ui.muted) "🔇" else "🔊", fontSize = 15.sp) }
                    if (ui.appLockOn) TextButton(onClick = onLock) { Text("🔒", fontSize = 15.sp) }
                    TextButton(onClick = onSettings) { Text("⚙️", fontSize = 16.sp) }
                }
                if (st.sourceKind == AvatarSourceKind.TECHNICAL_SAMPLE) {
                    Text("Temporary Sample — NOT final 21+ HUMAYRA", color = STheme.Warn, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                }
                ui.voiceWarn?.let { w ->
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp).background(Color(0xD9331C06), RoundedCornerShape(12.dp)).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("⚠️ $w", color = STheme.Warn, fontSize = 11.sp, modifier = Modifier.weight(1f))
                        TextButton(onClick = { PrivacyVoiceGuard.openTtsSettings(ctx) }) { Text("Fix TTS", color = STheme.Accent, fontSize = 11.sp) }
                    }
                }
                ui.confirmLbl?.let { lbl ->
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp).background(Color(0xE6281506), RoundedCornerShape(12.dp)).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(lbl, color = STheme.Warn, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        TextButton(onClick = onConfirmOk) { Text("Confirm", color = STheme.Good, fontWeight = FontWeight.Bold) }
                        TextButton(onClick = onConfirmNo) { Text("Cancel", color = STheme.Danger) }
                    }
                }
                Spacer(Modifier.weight(1f))
                if (showRig) {
                    Column(Modifier.fillMaxWidth().background(Color(0xD90B101D), RoundedCornerShape(14.dp)).border(1.dp, STheme.Border, RoundedCornerShape(14.dp)).padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(AvatarMotion.WAVE, AvatarMotion.SMILE, AvatarMotion.SIT, AvatarMotion.STAND, AvatarMotion.WALK, AvatarMotion.TURN, AvatarMotion.STRETCH, AvatarMotion.IDLE).forEach { m ->
                                OutlinedButton(onClick = { ctrl.setMotion(m) }) { Text(m.name, fontSize = 11.sp) }
                            }
                        }
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("←" to { ctrl.setJoystick(-0.15f, 0f, 0f) }, "→" to { ctrl.setJoystick(0.15f, 0f, 0f) }, "↑" to { ctrl.setJoystick(0f, -0.15f, 0f) }, "↓" to { ctrl.setJoystick(0f, 0.15f, 0f) }, "⟲" to { ctrl.setJoystick(0f, 0f, -20f) }, "⟳" to { ctrl.setJoystick(0f, 0f, 20f) }, "Reset" to { ctrl.resetPosition() }).forEach { (l, a) ->
                                OutlinedButton(onClick = a) { Text(l, fontSize = 11.sp) }
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(newPose, { newPose = it }, label = { Text("Pose name", fontSize = 11.sp) }, singleLine = true, modifier = Modifier.weight(1f))
                            Button(onClick = { val n = newPose.trim(); if (n.isNotEmpty()) { store.save(CustomPose(n)); poses = store.list(); newPose = "" } }) { Text("Save") }
                        }
                        if (poses.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            poses.forEach { p -> OutlinedButton(onClick = { ctrl.applyCustomPose(p) }) { Text(p.name, fontSize = 11.sp) } }
                        }
                    }
                }
                if (showHist) {
                    Column(Modifier.fillMaxWidth().heightIn(max = 260.dp).padding(top = 6.dp).background(Color(0xE60B101D), RoundedCornerShape(14.dp)).border(1.dp, STheme.Border, RoundedCornerShape(14.dp)).padding(10.dp).verticalScroll(rememberScrollState())) {
                        ui.history.takeLast(24).forEach { msg -> Text(msg, color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(bottom = 6.dp)) }
                    }
                }
                if (ui.caption.isNotBlank() || ui.logs.isNotBlank()) {
                    Column(Modifier.fillMaxWidth().padding(top = 6.dp).background(Color(0xCC0B101D), RoundedCornerShape(14.dp)).border(1.dp, STheme.Border, RoundedCornerShape(14.dp)).padding(10.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Caption", color = STheme.Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            TextButton(onClick = { showHist = !showHist }) { Text(if (showHist) "Hide Q&A" else "Full Q&A", color = STheme.Accent, fontSize = 11.sp) }
                            TextButton(onClick = onDismissCap) { Text("✕", color = STheme.Sub, fontSize = 12.sp) }
                        }
                        if (ui.caption.isNotBlank()) Text(ui.caption, color = Color.White, fontSize = 13.sp, modifier = Modifier.heightIn(max = 150.dp).verticalScroll(rememberScrollState()))
                        if (ui.logs.isNotBlank()) Text(ui.logs, color = STheme.Good, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    Modifier.fillMaxWidth().background(Color(0xD90B101D), RoundedCornerShape(16.dp))
                        .border(1.dp, STheme.Border, RoundedCornerShape(16.dp)).padding(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(modifier = Modifier.size(36.dp), onClick = { showRig = !showRig }) { Text("🕹️", fontSize = 16.sp) }
                    IconButton(modifier = Modifier.size(36.dp), onClick = onTools) { Text("⚡", fontSize = 16.sp) }
                    OutlinedTextField(input, { input = it }, placeholder = { Text("Ask anything or command...", fontSize = 12.sp) }, singleLine = true, modifier = Modifier.weight(1f))
                    IconButton(modifier = Modifier.size(36.dp), onClick = onMic) { Text("🎤", fontSize = 16.sp) }
                    IconButton(modifier = Modifier.size(36.dp), onClick = { val t = input.trim(); if (t.isNotEmpty()) { input = ""; onSend(t) } else onOrb() }) {
                        Text(if (input.isBlank()) "✦" else "➤", color = STheme.Accent, fontSize = 18.sp)
                    }
                }
            }
            if (ui.orbOpen) {
                Box(Modifier.fillMaxSize().background(Color(0xEB070A12)).clickable(onClick = onMic)) {
                    Column(Modifier.align(Alignment.Center).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Box(Modifier.size(120.dp).background(STheme.Accent.copy(0.22f), CircleShape).border(2.dp, STheme.Accent, CircleShape), contentAlignment = Alignment.Center) {
                            Text("✦", color = STheme.Accent, fontSize = 40.sp)
                        }
                        Text(ui.orbState, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        if (ui.orbReply.isNotBlank()) Text(ui.orbReply, color = STheme.Sub, fontSize = 14.sp)
                        SBtn("End Voice Session", danger = true, onClick = onOrbClose)
                    }
                }
            }
        }
    }
}
