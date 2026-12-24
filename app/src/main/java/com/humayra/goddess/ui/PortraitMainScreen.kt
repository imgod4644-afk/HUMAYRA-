package com.humayra.goddess.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.webkit.WebView
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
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
    var tab by remember { mutableIntStateOf(0) }
    var showRig by remember { mutableStateOf(false) }
    val wallBmp = remember(ui.wallPath) { File(ui.wallPath).takeIf { it.exists() }?.let { runCatching { BitmapFactory.decodeFile(it.absolutePath) }.getOrNull() } }
    val store = remember { MotionPresetStore(ctx) }
    var poses by remember { mutableStateOf(store.list()) }
    var newPose by remember { mutableStateOf("") }
    var webStage by remember { mutableStateOf<StageController?>(null) }
    val listState = rememberLazyListState()
    LaunchedEffect(tab, st.loaded, st.useWebVrm) { ctrl.setVisible(tab == 0 && st.loaded && !st.useWebVrm) }
    LaunchedEffect(st.path, st.useWebVrm) { if (st.useWebVrm && st.path.isNotBlank()) webStage?.loadAvatar(st.path) }
    LaunchedEffect(ui.history.size) { if (tab == 1 && ui.history.isNotEmpty()) listState.animateScrollToItem((ui.history.size - 1).coerceAtLeast(0)) }
    MaterialTheme(colorScheme = darkColorScheme(background = Cyber.Bg, surface = Cyber.Panel, primary = Cyber.Cyan)) {
        Box(Modifier.fillMaxSize().background(Cyber.Bg)) {
            CyberBackdrop(Modifier.fillMaxSize())
            if (wallBmp != null) Image(wallBmp.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alpha = 0.38f)
            FilamentAvatarBox(ctrl, Modifier.fillMaxSize())
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { c -> WebView(c).apply { webStage = StageController(c, this).also { it.init() } } },
                update = { wv -> wv.visibility = if (tab == 0 && st.useWebVrm) android.view.View.VISIBLE else android.view.View.GONE; if (tab == 0 && st.useWebVrm) webStage?.onVisible(); webStage?.setSpeaking(ui.status.startsWith("Speaking")) }
            )
            Column(Modifier.fillMaxSize().systemBarsPadding().imePadding().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CyberPanel(Modifier.weight(1f).clickable { tab = 0 }, cut = 8.dp, glow = if (tab == 0) listOf(Cyber.Cyan, Cyber.Violet) else listOf(Cyber.Panel, Cyber.Panel)) {
                        Text("🧊 3D Stage", color = if (tab == 0) Cyber.Cyan else Cyber.Sub, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.CenterHorizontally))
                    }
                    CyberPanel(Modifier.weight(1f).clickable { tab = 1 }, cut = 8.dp, glow = if (tab == 1) listOf(Cyber.Violet, Cyber.Pink) else listOf(Cyber.Panel, Cyber.Panel)) {
                        Text("💬 AI Chat (${ui.history.size})", color = if (tab == 1) Color.White else Cyber.Sub, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.CenterHorizontally))
                    }
                }
                ui.voiceWarn?.let { w -> CyberPanel(Modifier.fillMaxWidth(), cut = 8.dp, glow = listOf(Cyber.Warn, Cyber.Pink)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("⚠️ $w", color = Cyber.Warn, fontSize = 11.sp, modifier = Modifier.weight(1f))
                        TextButton(onClick = { PrivacyVoiceGuard.openTtsSettings(ctx) }) { Text("Fix TTS", color = Cyber.Cyan, fontSize = 11.sp) }
                    }
                } }
                ui.confirmLbl?.let { lbl -> CyberPanel(Modifier.fillMaxWidth(), cut = 8.dp, glow = listOf(Cyber.Warn, Cyber.Danger)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(lbl, color = Cyber.Warn, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        TextButton(onClick = onConfirmOk) { Text("Confirm", color = Cyber.Good, fontWeight = FontWeight.Bold) }
                        TextButton(onClick = onConfirmNo) { Text("Cancel", color = Cyber.Danger) }
                    }
                } }
                if (tab == 0) {
                    if (st.sourceKind == AvatarSourceKind.TECHNICAL_SAMPLE) Text("Temporary Sample — NOT final 21+ HUMAYRA", color = Cyber.Warn, fontSize = 11.sp)
                    if (!st.loaded) CyberPanel(Modifier.fillMaxWidth(), cut = 12.dp) {
                        Text("🧊 3D Hologram Stage", color = Cyber.Cyan, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text(st.error ?: st.detail, color = if (st.error != null) Cyber.Danger else Cyber.Sub, fontSize = 11.sp)
                        SBtn("Import .glb / .gltf / .vrm", true, onClick = onImport3d)
                        SBtn("Download Technical Rig Sample", onClick = onDlSample)
                    }
                    Spacer(Modifier.weight(1f))
                    if (showRig) CyberPanel(Modifier.fillMaxWidth(), cut = 10.dp) {
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(AvatarMotion.WAVE, AvatarMotion.SMILE, AvatarMotion.SIT, AvatarMotion.STAND, AvatarMotion.WALK, AvatarMotion.TURN, AvatarMotion.STRETCH, AvatarMotion.IDLE).forEach { m ->
                                OutlinedButton(onClick = { ctrl.setMotion(m); if (st.useWebVrm) webStage?.setPose(m.name.lowercase()) }) { Text(m.name, fontSize = 11.sp) }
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
                    if (ui.caption.isNotBlank()) CyberPanel(Modifier.fillMaxWidth(), cut = 8.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(ui.caption, color = Color.White, fontSize = 12.sp, maxLines = 3, modifier = Modifier.weight(1f))
                            IconButton(modifier = Modifier.size(26.dp), onClick = onDismissCap) { Text("✕", color = Cyber.Sub, fontSize = 11.sp) }
                        }
                    }
                } else {
                    LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ui.history) { msg ->
                            val isUser = msg.startsWith("user:", true)
                            val body = msg.substringAfter(":").trim().replace("**", "")
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start) {
                                CyberPanel(Modifier.widthIn(max = 300.dp), cut = 10.dp, glow = if (isUser) listOf(Cyber.Violet, Cyber.Pink) else listOf(Cyber.Cyan, Cyber.Violet)) {
                                    Text(if (isUser) "You" else ui.name, color = if (isUser) Cyber.Pink else Cyber.Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    Text(body, color = Color.White, fontSize = 13.sp)
                                }
                            }
                        }
                        if (ui.status.startsWith("Thinking") || ui.status.startsWith("Step") || ui.logs.isNotBlank()) item {
                            CyberPanel(Modifier.fillMaxWidth(), cut = 10.dp, glow = listOf(Cyber.Good, Cyber.Cyan)) {
                                if (ui.caption.isNotBlank()) Text(ui.caption, color = Color.White, fontSize = 13.sp)
                                if (ui.logs.isNotBlank()) Text(ui.logs, color = Cyber.Good, fontSize = 12.sp)
                            }
                        }
                    }
                }
                CyberPanel(Modifier.fillMaxWidth(), cut = 12.dp, glow = listOf(Cyber.Violet, Cyber.Cyan)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(modifier = Modifier.size(36.dp), onClick = { if (tab == 0) showRig = !showRig else tab = 0 }) { Text("🕹️", fontSize = 16.sp) }
                        IconButton(modifier = Modifier.size(36.dp), onClick = onTools) { Text("⚡", fontSize = 16.sp) }
                        OutlinedTextField(input, { input = it }, placeholder = { Text("Ask anything or command...", fontSize = 12.sp) }, singleLine = true, modifier = Modifier.weight(1f))
                        IconButton(modifier = Modifier.size(36.dp), onClick = onMic) { Text("🎤", fontSize = 16.sp) }
                        IconButton(modifier = Modifier.size(36.dp), onClick = { val t = input.trim(); if (t.isNotEmpty()) { input = ""; tab = 1; onSend(t) } else onOrb() }) {
                            Text(if (input.isBlank()) "✦" else "➤", color = Cyber.Cyan, fontSize = 18.sp)
                        }
                    }
                }
            }
            if (ui.orbOpen) CyberVoiceOrb(ui.orbState, ui.orbReply, onMic, onOrbClose)
        }
    }
}
