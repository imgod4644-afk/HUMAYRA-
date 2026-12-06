package com.humayra.goddess.ui

import android.content.*
import android.net.Uri
import android.provider.Settings
import android.speech.tts.TextToSpeech
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.humayra.goddess.ai.*
import com.humayra.goddess.avatar.FilamentAvatarController
import com.humayra.goddess.service.FloatingOverlayService
import com.humayra.goddess.shizuku.ShizukuBridge
import com.humayra.goddess.storage.AppConfig
private fun openSysSet(ctx: Context, act: String, pkg: Boolean = false) {
    val i = (if (pkg) Intent(act, Uri.parse("package:${ctx.packageName}")) else Intent(act)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { ctx.startActivity(i) }.onFailure { runCatching { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
}
private fun openAutoStart(ctx: Context) {
    val miui = Intent().setComponent(ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { ctx.startActivity(miui) }.onFailure { openSysSet(ctx, Settings.ACTION_APPLICATION_DETAILS_SETTINGS, true) }
}
@Composable
fun SettingsToolsPage(ctx: Context, cfg: AppConfig, cb: SettingsCallbacks, onSaved: () -> Unit) {
    var useShiz by remember { mutableStateOf(cfg.useShizuku) }
    var wa by remember { mutableStateOf(cfg.whatsappAssistant) }
    val shOk = ShizukuBridge.hasPermission()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SCard("APP PRESETS & SHIZUKU AUTO-CONTROL", "Shizuku: ${if (shOk) "AUTHORIZED" else "OFF"}") {
            SBtn("App Presets & Per-App Auto Control", true) { AppPresetsSheet.show(ctx) }
            SBtn("Authorize Shizuku") { ShizukuBridge.requestPermission() }
            SToggle("Use Shizuku Device Control", null, useShiz) { useShiz = it; cfg.useShizuku = it; onSaved() }
            SToggle("WhatsApp & W4B Auto-Draft", null, wa) { wa = it; cfg.whatsappAssistant = it; onSaved() }
        }
        SCard("SECURITY & SYSTEM TOOLS", null) {
            SBtn("CyberShield Security & Vault", true) { cb.onOpenShield() }
            SBtn("Live Phone Status (Phone Doctor)") { cb.onOpenDoctor() }
            SBtn("Tutorial & Guide") { cb.onTutorial() }
        }
        SCard("DIRECT SYSTEM SETTINGS REDIRECTS", "1-tap jump to exact Android / HyperOS page") {
            SBtn("Default Assistant (ASSIST)") { openSysSet(ctx, Settings.ACTION_VOICE_INPUT_SETTINGS) }
            SBtn("Display Over Other Apps") { openSysSet(ctx, Settings.ACTION_MANAGE_OVERLAY_PERMISSION, true) }
            SBtn("Modify System Settings (Write)") { openSysSet(ctx, Settings.ACTION_MANAGE_WRITE_SETTINGS, true) }
            SBtn("Notification Access") { openSysSet(ctx, Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS) }
            SBtn("Usage Access") { openSysSet(ctx, Settings.ACTION_USAGE_ACCESS_SETTINGS) }
            SBtn("Battery: No Restrictions") { openSysSet(ctx, Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, true) }
            SBtn("HyperOS Autostart") { openAutoStart(ctx) }
            SBtn("Accessibility Settings (Optional)") { openSysSet(ctx, Settings.ACTION_ACCESSIBILITY_SETTINGS) }
            SBtn("TTS Voice & Language Settings") { PrivacyVoiceGuard.openTtsSettings(ctx) }
        }
    }
}
@Composable
fun SettingsDiagnosticsPage(ctx: Context, cfg: AppConfig, ctrl: FilamentAvatarController, tts: TextToSpeech?, cb: SettingsCallbacks) {
    val st by ctrl.status.collectAsStateWithLifecycle()
    val vAudit = remember(tts, cfg.voiceLang, cfg.preferredVoiceName) { PrivacyVoiceGuard.auditVoice(tts, cfg) }
    val snap = remember { PrivacyVoiceGuard.snapshot(ctx, cfg) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SCard("GODGOD / HUMAYRA RUNTIME DIAGNOSTICS", "Pkg: com.humayra.goddess • v3.0.0") {
            Text("Filament: ${st.label} (${st.detail})", color = Color.White, fontSize = 12.sp)
            Text("Voice Audit: ${vAudit.summaryBn} (${vAudit.lang})", color = Color.White, fontSize = 12.sp)
            Text("Overlay: ${FloatingOverlayService.isRunning} • Cloud: ${snap.cloudTargets} • Shizuku: ${snap.shizuku}", color = STheme.Sub, fontSize = 12.sp)
            SBtn("Check GitHub APK Update", true) { cb.onCheckUpdate() }
        }
        SCard("THIRD-PARTY LICENSES (ATTRIBUTION.md)", "Honest status & open-source credits") {
            Text("• Google Filament 1.56.0 (Apache-2.0)\n• Llamatik / llama.cpp (MIT)\n• Shizuku API (Apache-2.0)\n• RobotExpressive.glb: Temporary rig sample ONLY (Apache-2.0, NOT final 21+ HUMAYRA)", color = STheme.Sub, fontSize = 12.sp)
        }
        SCard("KNOWN LIMITATIONS & DEFERRED", null) {
            Text("• Extra rigged 3D wardrobe outfits: Coming Later.\n• Final 21+ original HUMAYRA .glb awaits user import/review.\n• Female TTS requires installed engine voice data.", color = STheme.Warn, fontSize = 12.sp)
        }
    }
}
@Composable
fun ComposeSettingsHost(ctx: Context, cfg: AppConfig, ctrl: FilamentAvatarController, tts: TextToSpeech?, cb: SettingsCallbacks, onClose: () -> Unit) {
    var page by remember { mutableStateOf(SettingsPage.INDEX) }
    val st by ctrl.status.collectAsStateWithLifecycle()
    BackHandler { if (page == SettingsPage.INDEX) onClose() else page = SettingsPage.INDEX }
    MaterialTheme(colorScheme = darkColorScheme(background = STheme.Bg, surface = STheme.Card, primary = STheme.Accent)) {
        Surface(Modifier.fillMaxSize().systemBarsPadding(), color = STheme.Bg) {
            Column(Modifier.fillMaxSize()) {
                STopBar(page.title, { if (page == SettingsPage.INDEX) onClose() else page = SettingsPage.INDEX }, "Done") { cb.onSaved(); onClose() }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (page == SettingsPage.INDEX) {
                        SCatRow("🎙️", "Voice & Language", "Bangla/Banglish/English/Hindi & Female TTS", "${cfg.voiceLang}/${cfg.captionLang}") { page = SettingsPage.VOICE }
                        SCatRow("🧠", "AI Brain & Consent", "Offline GGUF, Cloud Privacy Consent & Keys", if (cfg.cloudConsentGranted) "Consent ON" else "Offline") { page = SettingsPage.BRAIN }
                        SCatRow("🧊", "Avatar & Wardrobe", "Filament 3D, Poses, Import & Wardrobe", if (st.loaded) "Rig Ready" else "No Model") { page = SettingsPage.AVATAR }
                        SCatRow("🫧", "Overlay Companion", "Mini/Talk/Focus, Drift/Dock & Quiet Hours", if (FloatingOverlayService.isRunning) cfg.overlayMode else "OFF") { page = SettingsPage.OVERLAY }
                        SCatRow("🛡️", "Permission & Privacy Center", "Mic, Cloud, Accessibility & Memory Wipe", if (cfg.flagSecure) "Shield Max" else "Review") { page = SettingsPage.PRIVACY }
                        SCatRow("⚡", "CyberShield, Presets & Shizuku", "App Presets, Phone Doctor & Direct Settings", if (ShizukuBridge.hasPermission()) "Shizuku ON" else "Tools") { page = SettingsPage.TOOLS }
                        SCatRow("🩺", "Diagnostics & About", "Renderer, Voice Audit, Licenses & Updates", "v3.0.0") { page = SettingsPage.DIAGNOSTICS }
                    } else when (page) {
                        SettingsPage.VOICE -> SettingsVoicePage(ctx, cfg, tts, cb.onSaved)
                        SettingsPage.BRAIN -> SettingsBrainPage(cfg, cb, cb.onSaved)
                        SettingsPage.AVATAR -> SettingsAvatarPage(ctx, cfg, ctrl, cb, cb.onSaved)
                        SettingsPage.OVERLAY -> SettingsOverlayPage(ctx, cfg, cb.onSaved)
                        SettingsPage.PRIVACY -> SettingsPrivacyPage(ctx, cfg, cb, cb.onSaved)
                        SettingsPage.TOOLS -> SettingsToolsPage(ctx, cfg, cb, cb.onSaved)
                        SettingsPage.DIAGNOSTICS -> SettingsDiagnosticsPage(ctx, cfg, ctrl, tts, cb)
                        SettingsPage.INDEX -> {}
                    }
                }
            }
        }
    }
}
