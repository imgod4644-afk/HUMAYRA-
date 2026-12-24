package com.humayra.goddess.ui

import android.content.*
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.core.content.ContextCompat
import com.humayra.goddess.ai.PrivacyVoiceGuard
import com.humayra.goddess.service.FloatingOverlayService
import com.humayra.goddess.storage.*
import java.util.Locale
@Composable
fun SettingsOverlayPage(ctx: Context, cfg: AppConfig, onSaved: () -> Unit) {
    var ovOn by remember { mutableStateOf(FloatingOverlayService.isRunning) }
    var mode by remember { mutableStateOf(cfg.overlayMode) }
    var move by remember { mutableStateOf(cfg.overlayMovement) }
    var scale by remember { mutableFloatStateOf(cfg.overlayScale) }
    var alpha by remember { mutableFloatStateOf(cfg.overlayAlpha) }
    var lowFps by remember { mutableStateOf(cfg.overlayLowPowerFps) }
    var greet by remember { mutableStateOf(cfg.optInGreeting) }
    var care by remember { mutableStateOf(cfg.proactiveCare) }
    var qStart by remember { mutableFloatStateOf(cfg.quietStartHr.toFloat()) }
    var qEnd by remember { mutableFloatStateOf(cfg.quietEndHr.toFloat()) }
    var chkMin by remember { mutableFloatStateOf(cfg.checkInMinutes.toFloat()) }
    var blk by remember { mutableStateOf(cfg.overlayBlacklistRaw) }
    val hasPerm = Settings.canDrawOverlays(ctx)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SCard("OVERLAY COMPANION MODE", "Safe window bounds; never reads other apps or hides mic.") {
            val permTxt = if (hasPerm) "Overlay permission GRANTED • Active: $ovOn" else "Overlay permission NOT granted"
            Text(permTxt, color = if (hasPerm) STheme.Good else STheme.Warn, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            if (!hasPerm) SBtn("Grant Display Over Other Apps", true) {
                runCatching { ctx.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
            SBtn(if (ovOn) "Stop Overlay Companion" else "Start Overlay Companion", primary = hasPerm && !ovOn, danger = ovOn) {
                val i = Intent(ctx, FloatingOverlayService::class.java)
                if (!Settings.canDrawOverlays(ctx)) runCatching { ctx.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                else if (ovOn) { ctx.stopService(i); cfg.overlayEnabled = false; ovOn = false; onSaved() }
                else { cfg.overlayEnabled = true; ContextCompat.startForegroundService(ctx, i); ovOn = true; onSaved() }
            }
        }
        SCard("MODE, MOVEMENT & BATTERY", "Mini=Low power • Talk=Voice session • Focus=Quiet") {
            SChips("Overlay Mode", listOf("MINI", "TALK", "FOCUS"), mode) {
                mode = it; cfg.overlayMode = it; onSaved()
                if (FloatingOverlayService.isRunning) runCatching { ContextCompat.startForegroundService(ctx, Intent(ctx, FloatingOverlayService::class.java).setAction(FloatingOverlayService.ACTION_REFRESH)) }
            }
            SChips("Movement Style", listOf("DRIFT", "DOCK", "FIXED"), move) {
                move = it; cfg.overlayMovement = it; onSaved()
                if (FloatingOverlayService.isRunning) runCatching { ContextCompat.startForegroundService(ctx, Intent(ctx, FloatingOverlayService::class.java).setAction(FloatingOverlayService.ACTION_REFRESH)) }
            }
            SSlider("Bubble Size", scale, 0.7f..1.4f, { String.format(Locale.US, "%.1fx", it) }) { scale = it; cfg.overlayScale = it }
            SSlider("Transparency", alpha, 0.4f..1.0f, { "${(it * 100).toInt()}%" }) { alpha = it; cfg.overlayAlpha = it }
            SToggle("Low-FPS Battery Saver (Mini Idle)", "Reduces idle redraw cost", lowFps) { lowFps = it; cfg.overlayLowPowerFps = it; onSaved() }
            SBtn("Apply Live Overlay Style") {
                onSaved()
                if (FloatingOverlayService.isRunning) runCatching { ContextCompat.startForegroundService(ctx, Intent(ctx, FloatingOverlayService::class.java).setAction(FloatingOverlayService.ACTION_REFRESH)) }
            }
        }
        SCard("PROACTIVE CHECK-IN & QUIET HOURS", "Zero covert mic; respects quiet hours.") {
            SToggle("Opt-In Greeting on App Open", null, greet) { greet = it; cfg.optInGreeting = it; onSaved() }
            SToggle("Scheduled Care Check-Ins", null, care) { care = it; cfg.proactiveCare = it; onSaved() }
            SSlider("Check-In Interval", chkMin, 15f..180f, { "${it.toInt()} min" }) { chkMin = it; cfg.checkInMinutes = it.toInt() }
            SSlider("Quiet Start Hour", qStart, 0f..23f, { "${it.toInt()}:00" }) { qStart = it; cfg.quietStartHr = it.toInt() }
            SSlider("Quiet End Hour", qEnd, 0f..23f, { "${it.toInt()}:00" }) { qEnd = it; cfg.quietEndHr = it.toInt() }
            SInput("App Blacklist (comma packages)", blk) { blk = it; cfg.overlayBlacklistRaw = it }
        }
    }
}
@Composable
fun SettingsPrivacyPage(ctx: Context, cfg: AppConfig, cb: SettingsCallbacks, onSaved: () -> Unit) {
    val mem = remember { MemoryStore(ctx) }
    var snap by remember { mutableStateOf(PrivacyVoiceGuard.snapshot(ctx, cfg)) }
    var accOpt by remember { mutableStateOf(cfg.accessibilityOptIn) }
    var cloud by remember { mutableStateOf(cfg.cloudConsentGranted) }
    var flagSec by remember { mutableStateOf(cfg.flagSecure) }
    var incog by remember { mutableStateOf(cfg.incognitoChat) }
    var clipG by remember { mutableStateOf(cfg.clipboardGuard) }
    var lockNotif by remember { mutableStateOf(cfg.lockScreenPrivacy) }
    var vpnAlert by remember { mutableStateOf(cfg.vpnDropAlert) }
    var confirmWipe by remember { mutableStateOf(false) }
    fun memStr() = "Memories: ${mem.getMemories().size} • Chats: ${mem.getHistory().size} • Reminders: ${mem.getReminders().size}"
    var memInfo by remember { mutableStateOf(memStr()) }
    if (confirmWipe) AlertDialog(
        onDismissRequest = { confirmWipe = false }, title = { Text("Confirm Local Wipe") },
        text = { Text("Clear saved memories, chat history, reminders, skills, and notification vault?") },
        confirmButton = { TextButton(onClick = { mem.panicWipeAll(false); memInfo = memStr(); confirmWipe = false }) { Text("Wipe", color = STheme.Danger) } },
        dismissButton = { TextButton(onClick = { confirmWipe = false }) { Text("Cancel") } }
    )
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SCard("PERMISSION AUDIT CENTER", "Offline core usable even if optional permissions denied.") {
            Text("Mic: ${if (snap.mic) "✅" else "❌"} • Notif: ${if (snap.notif) "✅" else "❌"} • Overlay: ${if (snap.overlay) "✅" else "❌"} • Shizuku: ${if (snap.shizuku) "✅" else "OFF"}", color = Color.White, fontSize = 12.sp)
            SBtn("Grant Runtime Permissions (Mic / Notif)", true) { cb.onRequestPerms(); snap = PrivacyVoiceGuard.snapshot(ctx, cfg) }
            SBtn("Refresh Permission Status") { snap = PrivacyVoiceGuard.snapshot(ctx, cfg) }
        }
        SCard("CLOUD CONSENT & ACCESSIBILITY", "Accessibility is OFF by default and never forced.") {
            SToggle("Cloud AI Data Consent", "Allows sending redacted prompt to cloud API", cloud) { cloud = it; cfg.cloudConsentGranted = it; snap = PrivacyVoiceGuard.snapshot(ctx, cfg); onSaved() }
            Text("Risk: Accessibility can expose on-screen text when enabled. Keep OFF unless needed.", color = STheme.Warn, fontSize = 11.sp)
            SToggle("Allow Accessibility Context", "Service: ${if (snap.accService) "ON" else "OFF"}", accOpt) { accOpt = it; cfg.accessibilityOptIn = it; snap = PrivacyVoiceGuard.snapshot(ctx, cfg); onSaved() }
            SBtn("Open Android Accessibility Settings") { runCatching { ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
        }
        SCard("CYBERSHIELD PRIVACY ARMOR", "Hardened local protection & vault controls") {
            SToggle("Block Screenshots (FLAG_SECURE)", null, flagSec) { flagSec = it; cfg.flagSecure = it; cb.onApplyFlags(); onSaved() }
            SToggle("Incognito Chat (No History/Memory)", null, incog) { incog = it; cfg.incognitoChat = it; onSaved() }
            SToggle("Clipboard Secret Guard", "Auto-clear copied OTP/Keys", clipG) { clipG = it; cfg.clipboardGuard = it; onSaved() }
            SToggle("Lock-Screen Notif Privacy", null, lockNotif) { lockNotif = it; cfg.lockScreenPrivacy = it; onSaved() }
            SToggle("VPN Drop Alert", null, vpnAlert) { vpnAlert = it; cfg.vpnDropAlert = it; onSaved() }
            SBtn("Open CyberShield Vault (.hvault / Lock / APK)", true) { cb.onOpenShield() }
        }
        ToolPermCard(ctx)
        SCard("PRIVATE LOCAL MEMORY CONTROL", memInfo) {
            SBtn("Clear Chat History Only") { mem.clearHistory(); memInfo = memStr() }
            SBtn("Clear Approved Memories Only") { mem.replaceAllMemories(emptyList()); memInfo = memStr() }
            SBtn("Wipe All Local Memory", danger = true) { confirmWipe = true }
        }
    }
}
@Composable
fun ToolPermCard(ctx: Context) {
    var tk by remember { mutableIntStateOf(0) }
    SCard("TOOL PERMISSIONS (AUTO / ASK / DENY)", "Tap any tool to cycle policy") {
        if (tk >= 0) com.humayra.goddess.security.ToolPermissionStore.listTools().forEach { t ->
            val c = com.humayra.goddess.security.ToolPermissionStore.get(ctx, t)
            SBtn("$t -> ${c.name}", c == com.humayra.goddess.security.ToolPerm.AUTO, c == com.humayra.goddess.security.ToolPerm.DENY) {
                val nx = when (c) { com.humayra.goddess.security.ToolPerm.ASK -> com.humayra.goddess.security.ToolPerm.AUTO; com.humayra.goddess.security.ToolPerm.AUTO -> com.humayra.goddess.security.ToolPerm.DENY; else -> com.humayra.goddess.security.ToolPerm.ASK }
                com.humayra.goddess.security.ToolPermissionStore.set(ctx, t, nx); tk++
            }
        }
    }
}
