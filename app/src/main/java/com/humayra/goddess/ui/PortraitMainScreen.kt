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
    MaterialTheme(colorScheme = darkColorScheme(background = Cyber.Bg, surface = Cyber.Panel, primary = Cyber.Cyan)) {
        Box(Modifier.fillMaxSize().background(Cyber.Bg)) {
            CyberBackdrop(Modifier.fillMaxSize())
            if (wallBmp != null) Image(wallBmp.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alpha = 0.38f)
            FilamentAvatarBox(ctrl, Modifier.fillMaxSize())
            BoxWithConstraints(Modifier.fillMaxSize().systemBarsPadding().imePadding().padding(10.dp)) {
                val wide = maxWidth > maxHeight
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    CyberPanel(Modifier.fillMaxWidth(), cut = 12.dp) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("👑", fontSize = 18.sp, modifier = Modifier.padding(end = 8.dp))
                            Column(Modifier.weight(1f)) {
                                Text("${ui.name} • ${ui.health}", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.clickable(onClick = onDoctor))
                                Text("${ui.status} • ${ui.langBadge}", color = Cyber.Cyan, fontSize = 11.sp, maxLines = 1)
                            }
                            TextButton(onClick = onMaster) { Text(if (ui.masterOn) "ON" else "OFF", color = if (ui.masterOn) Cyber.Good else Cyber.Danger, fontWeight = FontWeight.Bold) }
                            IconButton(modifier = Modifier.size(34.dp), onClick = onMute) { Text(if (ui.muted) "🔇" else "🔊", fontSize = 15.sp) }
                            if (ui.appLockOn) IconButton(modifier = Modifier.size(34.dp), onClick = onLock) { Text("🔒", fontSize = 14.sp) }
                            IconButton(modifier = Modifier.size(34.dp), onClick = onSettings) { Text("⚙️", fontSize = 16.sp) }
                        }
                    }
                    if (st.sourceKind == AvatarSourceKind.TECHNICAL_SAMPLE) Text("Temporary Sample — NOT final 21+ HUMAYRA", color = Cyber.Warn, fontSize = 11.sp)
                    ui.voiceWarn?.let { w ->
                        CyberPanel(Modifier.fillMaxWidth(), cut = 8.dp, glow = listOf(Cyber.Warn, Cyber.Pink)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("⚠️ $w", color = Cyber.Warn, fontSize = 11.sp, modifier = Modifier.weight(1f))
                                TextButton(onClick = { PrivacyVoiceGuard.openTtsSettings(ctx) }) { Text("Fix TTS", color = Cyber.Cyan, fontSize = 11.sp) }
                            }
                        }
                    }
                    ui.confirmLbl?.let { lbl ->
                        CyberPanel(Modifier.fillMaxWidth(), cut = 8.dp, glow = listOf(Cyber.Warn, Cyber.Danger)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(lbl, color = Cyber.Warn, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                TextButton(onClick = onConfirmOk) { Text("Confirm", color = Cyber.Good, fontWeight = FontWeight.Bold) }
                                TextButton(onClick = onConfirmNo) { Text("Cancel", color = Cyber.Danger) }
                            }
                        }
                    }
                    Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (wide) {
                            CyberPanel(Modifier.weight(0.42f).fillMaxHeight(), cut = 12.dp) {
                                Text("LIVE TELEMETRY", color = Cyber.Cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Text("3D Rig: ${if (st.loaded) "Active" else "None"}", color = Color.White, fontSize = 12.sp)
                                Text("Mode: ${ui.langBadge}", color = Cyber.Sub, fontSize = 11.sp)
                                Spacer(Modifier.weight(1f))
                                if (!st.loaded) {
                                    Text(st.error ?: st.detail, color = if (st.error != null) Cyber.Danger else Cyber.Sub, fontSize = 11.sp)
                                    SBtn("Import .glb / .vrm", true, onClick = onImport3d)
                                    SBtn("Download Test Sample", onClick = onDlSample)
                                }
                            }
                        }
                        Column(Modifier.weight(if (wide) 0.58f else 1f).fillMaxHeight(), verticalArrangement = Arrangement.Bottom) {
                            if (!wide && !st.loaded) {
                                CyberPanel(Modifier.fillMaxWidth().padding(bottom = 8.dp), cut = 12.dp) {
                                    Text("🧊 3D Hologram Stage", color = Cyber.Cyan, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    Text(st.error ?: st.detail, color = if (st.error != null) Cyber.Danger else Cyber.Sub, fontSize = 11.sp)
                                    SBtn("Import .glb / .gltf / .vrm", true, onClick = onImport3d)
                                    SBtn("Download Technical Rig Sample", onClick = onDlSample)
                                }
                                Spacer(Modifier.weight(1f))
                            } else Spacer(Modifier.weight(1f))
                            if (showRig) {
                                CyberPanel(Modifier.fillMaxWidth().padding(bottom = 6.dp), cut = 10.dp) {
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
                                        OutlinedTextField(newPose, { newPose = it }, label = { Text("Pose", fontSize = 11.sp) }, singleLine = true, modifier = Modifier.weight(1f))
                                        Button(onClick = { val n = newPose.trim(); if (n.isNotEmpty()) { store.save(ctrl.capturePose(n)); poses = store.list(); newPose = "" } }) { Text("Save") }
                                    }
                                    if (poses.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        poses.forEach { p -> OutlinedButton(onClick = { ctrl.applyCustomPose(p) }) { Text(p.name, fontSize = 11.sp) } }
                                    }
                                }
                            }
                            if (showHist && ui.history.isNotEmpty()) CyberPanel(Modifier.fillMaxWidth().heightIn(max = 200.dp).padding(bottom = 6.dp), cut = 10.dp) {
                                Column(Modifier.verticalScroll(rememberScrollState())) { ui.history.takeLast(20).forEach { Text(it, color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(bottom = 5.dp)) } }
                            }
                            if (ui.caption.isNotBlank() || ui.logs.isNotBlank()) CyberPanel(Modifier.fillMaxWidth(), cut = 10.dp) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text("HUMAYRA", color = Cyber.Cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    if (ui.history.isNotEmpty()) TextButton(onClick = { showHist = !showHist }) { Text(if (showHist) "Hide Q&A" else "Q&A (${ui.history.size})", color = Cyber.Violet, fontSize = 11.sp) }
                                    IconButton(modifier = Modifier.size(28.dp), onClick = onDismissCap) { Text("✕", color = Cyber.Sub, fontSize = 12.sp) }
                                }
                                if (ui.caption.isNotBlank()) Text(ui.caption, color = Color.White, fontSize = 13.sp, modifier = Modifier.heightIn(max = 150.dp).verticalScroll(rememberScrollState()))
                                if (ui.logs.isNotBlank()) Text(ui.logs, color = Cyber.Good, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                            }
                        }
                    }
                    CyberPanel(Modifier.fillMaxWidth(), cut = 12.dp, glow = listOf(Cyber.Violet, Cyber.Cyan)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(modifier = Modifier.size(36.dp), onClick = { showRig = !showRig }) { Text("🕹️", fontSize = 16.sp) }
                            IconButton(modifier = Modifier.size(36.dp), onClick = onTools) { Text("⚡", fontSize = 16.sp) }
                            OutlinedTextField(input, { input = it }, placeholder = { Text("Ask anything or command...", fontSize = 12.sp) }, singleLine = true, modifier = Modifier.weight(1f))
                            IconButton(modifier = Modifier.size(36.dp), onClick = onMic) { Text("🎤", fontSize = 16.sp) }
                            IconButton(modifier = Modifier.size(36.dp), onClick = { val t = input.trim(); if (t.isNotEmpty()) { input = ""; onSend(t) } else onOrb() }) {
                                Text(if (input.isBlank()) "✦" else "➤", color = Cyber.Cyan, fontSize = 18.sp)
                            }
                        }
                    }
                }
            }
            if (ui.orbOpen) CyberVoiceOrb(ui.orbState, ui.orbReply, onMic, onOrbClose)
        }
    }
}
