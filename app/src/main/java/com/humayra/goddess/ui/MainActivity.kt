package com.humayra.goddess.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.*
import android.provider.Settings
import android.view.WindowManager
import android.widget.*
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.*
import androidx.biometric.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.work.*
import com.humayra.goddess.actions.DirectCommandRouter
import com.humayra.goddess.ai.HybridBrain
import com.humayra.goddess.avatar.*
import com.humayra.goddess.security.*
import com.humayra.goddess.service.*
import com.humayra.goddess.storage.*
import kotlinx.coroutines.*
import java.io.File
import java.util.concurrent.TimeUnit
class MainActivity : AppCompatActivity() {
    private lateinit var cfg: AppConfig; private lateinit var mem: MemoryStore; private lateinit var ctrl: FilamentAvatarController
    private lateinit var sess: HumayraSession
    private var showSet by mutableStateOf(false); private var unlocked by mutableStateOf(false); private var lockFail by mutableStateOf("")
    private var wasBg = false; private var pendingPass = ""
    private val pickTextGguf = registerForActivityResult(ActivityResultContracts.OpenDocument()) { u -> imp(u, "models") { cfg.localTextModelPath = it } }
    private val pickVisionGguf = registerForActivityResult(ActivityResultContracts.OpenDocument()) { u -> imp(u, "models") { cfg.localVisionModelPath = it } }
    private val pickMmproj = registerForActivityResult(ActivityResultContracts.OpenDocument()) { u -> imp(u, "models") { cfg.localVisionMmprojPath = it } }
    private val pickWall = registerForActivityResult(ActivityResultContracts.OpenDocument()) { u -> imp(u, "walls") { p -> cfg.stageWallpaperPath = p; sess.syncUi() } }
    private val pickApk = registerForActivityResult(ActivityResultContracts.OpenDocument()) { u -> if (u != null) MainActivityTools.inspectApk(this, u) }
    private val permLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { sess.syncUi() }
    private val pickAvatar = registerForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        imp(u, "avatars") { p -> when (val c = GlbValidator.validate(File(p))) {
            is GlbCheckResult.Invalid -> { File(p).delete(); sess.ui = sess.ui.copy(status = "Invalid 3D", caption = c.reason) }
            is GlbCheckResult.Valid -> android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ val f = File(p); if (ctrl.loadFile(f, AvatarSourceKind.USER_IMPORTED)) { cfg.addAvatar(AvatarProfile(f.nameWithoutExtension, "Custom", p)); cfg.activeAvatarPath = p } else { f.delete(); sess.ui = sess.ui.copy(status = "3D Load Failed", caption = ctrl.status.value.error ?: "Invalid 3D") } }, 280L)
        } }
    }
    private val exportVault = registerForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { u ->
        if (u != null) { contentResolver.openOutputStream(u)?.use { it.write(CryptoVault.encryptWithPassphrase(mem.exportBundle(), pendingPass).toByteArray()) }; Toast.makeText(this, "✅ .hvault Saved", Toast.LENGTH_SHORT).show() }
    }
    private val importVault = registerForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        if (u != null) { val b = contentResolver.openInputStream(u)?.bufferedReader()?.readText().orEmpty(); CryptoVault.decryptWithPassphrase(b, pendingPass).onSuccess { mem.importBundle(it); Toast.makeText(this, "✅ Restored!", Toast.LENGTH_SHORT).show() }.onFailure { Toast.makeText(this, "❌ ভুল পাসওয়ার্ড", Toast.LENGTH_SHORT).show() } }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState); cfg = AppConfig(this); mem = MemoryStore(this); ctrl = FilamentAvatarController(this)
        sess = HumayraSession(this, cfg, mem, ctrl) { reqPerms() }; applyFlags(); (CrashGuard.readAndClearCrash(this) ?: if (CrashGuard.isCanarySet(this)) "Native 3D crash at [${CrashGuard.getStep(this)}]" else null)?.let { AlertDialog.Builder(this).setTitle("⚠️ Crash Recovered").setMessage(it.take(900)).setPositiveButton("OK", null).show() }; sess.initTts(); sess.syncUi(); ensureCare(); handleIntent(intent); checkLock()
        setContent {
            if (!unlocked && cfg.appLockEnabled && cfg.realPinHash.isNotBlank()) VaultLockOverlay(cfg, lockFail, { handlePin(it) }, { checkLock() })
            else Box(Modifier.fillMaxSize()) {
            PortraitMainScreen(
                this@MainActivity, sess.ui, ctrl, { toggleMaster() },
                { sess.ui = sess.ui.copy(muted = !sess.ui.muted); if (sess.ui.muted) sess.tts?.stop() },
                { unlocked = false; checkLock() }, { openDoc() }, { ctrl.pause(); ctrl.setVisible(false); showSet = true }, { pickAvatar.launch(arrayOf("*/*")) },
                { MainActivityTools.download(this@MainActivity, cfg, "avatar", { sess.ui = sess.ui.copy(status = it) }) { f -> ctrl.loadFile(f, AvatarSourceKind.TECHNICAL_SAMPLE) } },
                { showTools() }, { sess.startMic(false) }, { sess.openOrb() }, { sess.closeOrb() }, { sess.sendMsg(it) },
                { sess.confirmOk() }, { sess.confirmNo() }, { sess.ui = sess.ui.copy(caption = "", logs = "") }
            )
            if (showSet) ComposeSettingsHost(this@MainActivity, cfg, ctrl, sess.tts, setCbs()) { showSet = false; ctrl.setVisible(true); ctrl.resume(); sess.syncUi() }
        }
        }
    }
    override fun onStart() { super.onStart(); if (wasBg && cfg.appLockEnabled && cfg.autoLockOnLeave) { wasBg = false; unlocked = false; checkLock() } }
    override fun onStop() { super.onStop(); wasBg = true }
    override fun onDestroy() { sess.destroy(); ctrl.detach(); super.onDestroy() }
    private fun applyFlags() { if (cfg.flagSecure) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE) else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    private fun toggleMaster() {
        cfg.masterEnabled = !cfg.masterEnabled; sess.syncUi()
        if (cfg.masterEnabled) ensureCare() else { sess.stopAll(); stopService(Intent(this, CompanionCareService::class.java)); stopService(Intent(this, FloatingOverlayService::class.java)) }
    }
    private fun openDoc() = PhoneDoctorSheet.showDoctor(this) { sess.sendMsg("ফোনের ব্যাটারি, তাপমাত্রা ও RAM দেখে পরামর্শ দাও।") }
    private fun openShield() = CyberShieldSheet.show(this, CyberShieldCallbacks({ pendingPass = it; exportVault.launch("humayra_backup.hvault") }, { pendingPass = it; importVault.launch(arrayOf("*/*")) }, { pickApk.launch(arrayOf("*/*")) }, { applyFlags() }, { reqPerms() }))
    private fun checkLock() {
        if (!cfg.appLockEnabled || unlocked || cfg.realPinHash.isBlank()) { unlocked = true; sess.maybeGreet(); return }
        if (cfg.biometricEnabled && BiometricManager.from(this).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS) {
            BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(r: BiometricPrompt.AuthenticationResult) { unlocked = true; cfg.decoyActive = false; cfg.failedAttempts = 0; lockFail = ""; sess.maybeGreet() }
            }).authenticate(BiometricPrompt.PromptInfo.Builder().setTitle("🔐 Unlock HUMAYRA").setNegativeButtonText("Use PIN").build())
        }
    }
    private fun handlePin(raw: String) {
        val h = CryptoVault.hashPin(raw.trim())
        when {
            h == cfg.realPinHash -> { unlocked = true; cfg.decoyActive = false; cfg.failedAttempts = 0; lockFail = ""; sess.maybeGreet() }
            cfg.decoyPinHash.isNotBlank() && h == cfg.decoyPinHash -> { unlocked = true; cfg.decoyActive = true; lockFail = ""; sess.syncUi() }
            else -> { cfg.failedAttempts++; if (cfg.intruderSelfie) IntruderCamera.captureSilent(this); if (cfg.autoWipeOn5Fails && cfg.failedAttempts >= 5) { mem.panicWipeAll(true); finish() } else lockFail = "❌ Wrong PIN (${cfg.failedAttempts})" }
        }
    }
    private fun showTools() {
        val items = arrayOf("👁 Watch Screen", "🔔 Notification Vault", "🛡️ CyberShield", "📱 App Presets", "🫧 Toggle Overlay", "🩺 Phone Doctor", "☀️ Keep Screen On: ${sess.ui.keepOn}", "📖 Guide", "⏹ Stop AI")
        AlertDialog.Builder(this).setTitle("⚡ JARVIS Tools").setItems(items) { _, i -> when (i) {
            0 -> ScreenCaptureService.captureBestFrame(this, "Analyze screen") { b -> sess.sendMsg("স্ক্রিনে কী চলছে বলো", b) }
            1 -> AlertDialog.Builder(this).setTitle("🔔 Notification Vault").setMessage(NotificationVault(this).formattedDigest()).setNeutralButton("Clear") { _, _ -> NotificationVault(this).clear() }.setPositiveButton("OK", null).show()
            2 -> openShield(); 3 -> AppPresetsSheet.show(this); 4 -> MainActivityTools.toggleOverlay(this); 5 -> openDoc()
            6 -> { val on = !sess.ui.keepOn; MainActivityTools.setKeepScreen(this, on); sess.ui = sess.ui.copy(keepOn = on) }
            7 -> GuideTutorialSheet.show(this); 8 -> sess.stopAll()
        } }.show()
    }
    private fun setCbs() = SettingsCallbacks(
        { pickTextGguf.launch(arrayOf("*/*")) }, { pickVisionGguf.launch(arrayOf("*/*")) }, { pickMmproj.launch(arrayOf("*/*")) },
        { pickAvatar.launch(arrayOf("*/*")) }, { pickWall.launch(arrayOf("image/*")) },
        { MainActivityTools.download(this@MainActivity, cfg, it, { s -> sess.ui = sess.ui.copy(status = s) }) { f -> ctrl.loadFile(f, AvatarSourceKind.TECHNICAL_SAMPLE) } },
        { sess.syncUi() }, { reqPerms() }, { MainActivityTools.checkUpdate(this) }, { GuideTutorialSheet.show(this) }, { applyFlags() }, { openShield() }, { openDoc() }
    )
    private fun imp(uri: Uri?, dir: String, ok: (String) -> Unit) {
        if (uri == null) return; sess.ui = sess.ui.copy(status = "Importing...")
        lifecycleScope.launch { val f = FileImportUtils.copyToInternal(this@MainActivity, uri, dir); ok(f.absolutePath); sess.ui = sess.ui.copy(status = "Imported: ${f.name}") }
    }
    private fun ensureCare() {
        reqPerms(); if (!cfg.masterEnabled) return
        WorkManager.getInstance(this).enqueueUniquePeriodicWork("humayra_care_periodic", ExistingPeriodicWorkPolicy.KEEP, PeriodicWorkRequestBuilder<CareCheckWorker>(15, TimeUnit.MINUTES).build())
        runCatching { ContextCompat.startForegroundService(this, Intent(this, CompanionCareService::class.java)) }
        lifecycleScope.launch { while (isActive && cfg.masterEnabled) { if (lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)) sess.syncUi(); delay(15000) } }
    }
    private fun reqPerms() {
        val l = mutableListOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA, Manifest.permission.READ_CONTACTS, Manifest.permission.CALL_PHONE)
        if (Build.VERSION.SDK_INT >= 33) l.add(Manifest.permission.POST_NOTIFICATIONS)
        if (Build.VERSION.SDK_INT >= 31) l.add(Manifest.permission.BLUETOOTH_CONNECT)
        permLauncher.launch(l.filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }.toTypedArray())
    }
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); handleIntent(intent) }
    private fun handleIntent(i: Intent?) {
        if (i?.getBooleanExtra("open_doctor", false) == true) { openDoc(); return }
        i?.getStringExtra("preset_pkg")?.let { p -> AppPresetsSheet.showForApp(this, p, i.getStringExtra("preset_lbl") ?: p); return }
        if (i?.action == Intent.ACTION_ASSIST && cfg.masterEnabled) { sess.openOrb(); return }
        val id = i?.getStringExtra("edit_id") ?: return
        MainActivityTools.showWaEdit(this, id, i.getStringExtra("edit_sender").orEmpty(), i.getStringExtra("edit_draft").orEmpty())
    }
}
