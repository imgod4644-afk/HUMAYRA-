package com.humayra.goddess.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.os.*
import android.speech.*
import android.speech.tts.*
import com.humayra.goddess.core.*
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.humayra.goddess.actions.*
import com.humayra.goddess.ai.*
import com.humayra.goddess.avatar.*
import com.humayra.goddess.service.*
import com.humayra.goddess.storage.*
import com.humayra.goddess.telemetry.PhoneDoctorTelemetry
import kotlinx.coroutines.*

class HumayraSession(
    private val act: AppCompatActivity, val cfg: AppConfig, val mem: MemoryStore,
    val ctrl: FilamentAvatarController, private val onPermReq: () -> Unit
) {
    var ui by mutableStateOf(PortraitUiState()); var tts: TextToSpeech? = null; var ttsReady = false
    private var sr: SpeechRecognizer? = null; private var job: Job? = null
    private var pendingConfirm: (() -> Unit)? = null; private var greeted = false
    private var sttLangTry = 0
    fun syncUi() {
        val t = PhoneDoctorTelemetry.collect(act, false)
        val h = if (cfg.decoyActive) listOf("assistant: Welcome! Ask me anything.") else mem.getHistory().takeLast(24).map { "${it.role}: ${it.text}" }
        val vWarn = if (ttsReady) PrivacyVoiceGuard.auditVoice(tts, cfg).takeIf { it.state == VoiceAuditState.MISSING_LANG_VOICE }?.let { "${it.summaryBn}: ${it.hintBn}" } else null
        ui = ui.copy(name = cfg.companionName, masterOn = cfg.masterEnabled, health = "${t.batteryPct}%•${t.tempC.toInt()}°C", langBadge = "${cfg.voiceLang}/${cfg.captionLang}", wallPath = cfg.stageWallpaperPath, appLockOn = cfg.appLockEnabled && cfg.realPinHash.isNotBlank(), history = h, voiceWarn = vWarn)
    }
    fun maybeGreet() {
        if (greeted || !cfg.masterEnabled || !cfg.optInGreeting || PrivacyVoiceGuard.isQuietNow(cfg)) return
        greeted = true
        val g = if (cfg.captionLang == "ENGLISH") "Hello ${cfg.userName}, ${cfg.companionName} is ready." else "হ্যালো ${cfg.userName}, আমি ${cfg.companionName}!"
        ui = ui.copy(caption = g, status = "Ready")
    }
    fun stopAll() { job?.cancel(); HybridBrain.stopAll(); tts?.stop(); sr?.destroy(); sr = null; ctrl.setMotion(AvatarMotion.IDLE); ui = ui.copy(status = "Stopped") }
    fun confirmOk() { pendingConfirm?.invoke(); pendingConfirm = null; ui = ui.copy(confirmLbl = null) }
    fun confirmNo() { pendingConfirm = null; ui = ui.copy(confirmLbl = null) }
    fun openOrb() { ui = ui.copy(orbOpen = true, orbReply = "", orbState = "Listening..."); cfg.handsFreeLoop = true; startMic(true) }
    fun closeOrb() { ui = ui.copy(orbOpen = false); sr?.cancel(); tts?.stop(); ctrl.setMotion(AvatarMotion.IDLE) }
    fun initTts() {
        tts = TextToSpeech(act) { st -> if (st == TextToSpeech.SUCCESS) {
            ttsReady = true; syncUi()
            tts?.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) { act.runOnUiThread { ctrl.setMotion(AvatarMotion.SPEAK); ui = ui.copy(orbState = "Speaking...", status = "Speaking") } }
                override fun onDone(id: String?) { act.runOnUiThread { ctrl.setMotion(AvatarMotion.IDLE); if (ui.orbOpen && cfg.handsFreeLoop && cfg.masterEnabled) { ui = ui.copy(orbState = "Listening..."); act.lifecycleScope.launch { delay(350); if (ui.orbOpen) startMic(true) } } else ui = ui.copy(status = "Idle") } }
                @Deprecated("Deprecated") override fun onError(id: String?) { act.runOnUiThread { ctrl.setMotion(AvatarMotion.IDLE); if (ui.orbOpen && cfg.handsFreeLoop && cfg.masterEnabled) act.lifecycleScope.launch { delay(420); if (ui.orbOpen) startMic(true) } } }
            })
        } }
    }
    fun speak(t: String) {
        if (ui.muted || !cfg.masterEnabled || (!cfg.readAloud && !ui.orbOpen)) return
        val sp = VoiceHelper.cleanForSpeech(t); if (sp.isBlank()) { if (ui.orbOpen && cfg.handsFreeLoop) startMic(true); return }
        runCatching { sr?.destroy(); sr = null }; if (ui.orbOpen) ui = ui.copy(orbReply = sp, orbState = "Speaking...")
        if (!ttsReady) { ui = ui.copy(voiceWarn = "TTS প্রস্তুত নয়"); return }
        val audit = PrivacyVoiceGuard.auditVoice(tts, cfg)
        val ok = VoiceHelper.applyFemaleVoice(tts, sp, cfg.ttsPitch, cfg.ttsSpeed, cfg.preferredVoiceName, cfg.voiceLang)
        if (!ok || audit.state == VoiceAuditState.MISSING_LANG_VOICE) { ui = ui.copy(status = "Voice Missing", voiceWarn = "${audit.summaryBn}: ${audit.hintBn}"); return }
        ui = ui.copy(voiceWarn = null)
        val rc = tts?.speak(sp, TextToSpeech.QUEUE_FLUSH, Bundle().apply { putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, "u") }, "u") ?: TextToSpeech.ERROR
        if (rc != TextToSpeech.SUCCESS && ui.orbOpen && cfg.handsFreeLoop) act.lifecycleScope.launch { delay(850); if (ui.orbOpen) startMic(true) }
    }
    fun startMic(orbMode: Boolean) {
        if (!cfg.masterEnabled) return
        if (ContextCompat.checkSelfPermission(act, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) { onPermReq(); return }
        if (!SpeechRecognizer.isRecognitionAvailable(act)) { ui = ui.copy(status = "STT নেই", caption = "ফোনে স্পিচ সার্ভিস নেই — Google অ্যাপ আপডেট করুন।"); return }
        runCatching { sr?.destroy(); sr = null }; ctrl.setMotion(AvatarMotion.LISTEN); var last = ""
        val eng31 = if (Build.VERSION.SDK_INT >= 31) runCatching { SpeechRecognizer.createOnDeviceSpeechRecognizer(act) }.getOrNull() else null
        sr = SpeechRecognizer.createSpeechRecognizer(act).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(p0: Bundle?) { ui = ui.copy(status = "Listening...", orbState = "Listening...") }
                override fun onPartialResults(b: Bundle?) { b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.takeIf { it.isNotBlank() }?.let { last = it; ui = ui.copy(orbState = it) } }
                override fun onResults(b: Bundle?) {
                    val t = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty().ifBlank { last }
                    last = ""; runCatching { sr?.destroy(); sr = null }; ctrl.setMotion(AvatarMotion.IDLE)
                    if (t.isNotBlank()) { ui = ui.copy(orbState = "Thinking..."); sendMsg(t) }
                    else if (orbMode && cfg.handsFreeLoop && ui.orbOpen) act.lifecycleScope.launch { delay(400); startMic(true) }
                }
                override fun onError(e: Int) {
                    val p = last.trim(); last = ""; runCatching { sr?.destroy(); sr = null }; ctrl.setMotion(AvatarMotion.IDLE)
                    if (p.isNotBlank() && e in listOf(6, 7, 8)) { ui = ui.copy(orbState = "Thinking..."); sendMsg(p); return }
                    if (e == 12 && sttLangTry < 3) { sttLangTry++; ui = ui.copy(status = "ভাষা বদলে চেষ্টা"); startMic(orbMode); return }
                    if (e == 9) { onPermReq(); return }
                    ui = ui.copy(status = "STT $e", orbState = "Thinking...")
                    act.lifecycleScope.launch {
                        val wav = NoiseCanceledVoiceMic.recordCleanWav(act, 6000L)
                        val txt = if (wav != null) CloudAiClient.hearAudio(cfg, wav, "audio/wav") else null
                        if (!txt.isNullOrBlank()) { sendMsg(txt); return@launch }
                        ui = ui.copy(status = "Mic error $e", orbState = "Tap Mic", caption = "কথা ধরতে পারিনি ($e)। আবার চাপো।")
                        if (orbMode && cfg.handsFreeLoop && ui.orbOpen) { delay(700); startMic(true) }
                    }
                    if (orbMode && cfg.handsFreeLoop && cfg.masterEnabled && ui.orbOpen && e != 9) act.lifecycleScope.launch { delay(550); if (ui.orbOpen) startMic(true) }
                }
                override fun onBeginningOfSpeech() {} override fun onBufferReceived(p0: ByteArray?) {} override fun onEndOfSpeech() {} override fun onEvent(p0: Int, p1: Bundle?) {} override fun onRmsChanged(v: Float) {}
            })
            val lang = when (sttLangTry) { 0 -> PrivacyVoiceGuard.speechLangTag(cfg.voiceLang); 1 -> "bn-IN"; 2 -> "bn-BD"; else -> "" }
            val si = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            if (lang.isNotBlank()) si.putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang)
            startListening(si)
        }
    }
    fun sendMsg(text: String, img: ByteArray? = null) {
        if (!cfg.masterEnabled) { ui = ui.copy(status = "Standby", caption = "Master Switch OFF আছে।"); return }
        ui = ui.copy(status = "Thinking...", caption = "...", logs = ""); mem.appendHistory("user", text); job?.cancel()
        job = act.lifecycleScope.launch {
            LocalBrain.think(act, text)?.let { rt ->
                if (rt.question != null) { mem.appendHistory("assistant", rt.question!!); ui = ui.copy(status = "প্রশ্ন", caption = rt.question); speak(rt.question!!); return@launch }
                val t0 = SystemClock.uptimeMillis()
                val out = ToolBus.run(act, rt.calls, cfg)
                val bad = out.filter { it.startsWith("❌") || it.startsWith("⚠️") }
                val okc = out.count { it.startsWith("✅") }
                val ms = SystemClock.uptimeMillis() - t0
                Latency.lastFastMs = ms
                val cap = if (bad.isEmpty()) out.joinToString(" • ") else (if (okc > 0) "✅ $okc · ⚠️ ${bad.size}\n" else "") + bad.joinToString("\n")
                mem.appendHistory("assistant", cap); syncUi(); ui = ui.copy(status = "⚡ ${ms}ms", caption = cap)
                speak(cap.replace(Regex("\\(\\d+ms\\)"), "")); return@launch
            }
            FastPath.match(act, text)?.let { fp ->
                val t0 = SystemClock.uptimeMillis()
                val out = ToolBus.run(act, fp, cfg).joinToString(" • ")
                val ms = SystemClock.uptimeMillis() - t0
                Latency.lastFastMs = ms
                mem.appendHistory("assistant", out); syncUi()
                ui = ui.copy(status = "⚡ ${ms}ms", caption = out, logs = "")
                speak(out); return@launch
            }
            val q = if (img == null) withContext(Dispatchers.Default) { DirectCommandRouter.matchQuick(act, text) } else emptyList()
            if (q.isNotEmpty()) {
                val logs = ActionExecutor.executeAll(act, q, cbs())
                val sp = logs.firstOrNull { it.startsWith("❌") || it.startsWith("⚠️") } ?: if (Regex("[\\u0980-\\u09FF]").containsMatchIn(text)) "একদম ঠিক আছে!" else "Done!"
                mem.appendHistory("assistant", sp); syncUi(); ui = ui.copy(status = "Instant", caption = sp, logs = logs.joinToString(" | ")); speak(sp); return@launch
            }
            var cur = text
            for (step in 0..5) {
                var buf = ""; var tick = 0L
                val (raw, eng) = HybridBrain.ask(act, cur, if (step == 0) img else null) { d ->
                    buf += d; val now = SystemClock.uptimeMillis()
                    if (now - tick > 70L || d.contains("\n")) { tick = now; act.runOnUiThread { ui = ui.copy(caption = buf) } }
                }
                val p = ActionParser.parse(raw)
                var cap = p.spokenText.replace(Regex("<status[^>]*>.*?</status>|<status[^>]*/>"), "").replace("**", "").trim()
                if (p.actions.isNotEmpty()) ui = ui.copy(status = "Step ${step + 1} • কাজ চলছে", caption = cap)
                val logs = if (p.actions.isNotEmpty()) ActionExecutor.executeAll(act, p.actions, cbs()) else emptyList()
                val bad = logs.filter { it.startsWith("❌") || it.startsWith("⚠️") }
                val okc = logs.count { it.startsWith("✅") }
                if (logs.isNotEmpty()) {
                    ui = ui.copy(status = "Step ${step + 1} • ✅$okc ⚠️${bad.size} • $eng")
                    if (cap.isBlank()) cap = when { bad.isEmpty() -> "✅ $okc টা কাজ হয়েছে"; okc == 0 -> bad.first(); else -> "✅ $okc হয়েছে · ⚠️ ${bad.size} আটকে গেছে" }
                    if (bad.isNotEmpty()) cap = cap + "\n" + bad.joinToString("\n")
                } else if (cap.isBlank()) cap = "আবার বলো?"
                mem.appendHistory("assistant", cap); syncUi(); ui = ui.copy(caption = cap); speak(p.voiceText.ifBlank { cap }.replace(Regex("\\(\\d+ms\\)"), ""))
                val endTag = raw.contains("<status", true) && (raw.contains("complete", true) || raw.contains("wait_for_user_need", true)); if (endTag || (!p.needsContinue && logs.isEmpty()) || step == 5) break
                delay(650); cur = "Tool results: ${logs.joinToString(" | ")}. Continue or give verified summary."
            }
        }
    }
    private fun cbs() = object : ActionCallbacks {
        override fun onPose(pose: String) { ctrl.setMotion(runCatching { AvatarMotion.valueOf(pose.uppercase()) }.getOrDefault(AvatarMotion.WAVE)) }
        override fun onWatchScreen(prompt: String) = ScreenCaptureService.captureBestFrame(act, prompt) { b -> sendMsg(prompt, b) }
        override fun onConfirmRequired(label: String, executeConfirmed: () -> Unit) { act.runOnUiThread { pendingConfirm = executeConfirmed; ui = ui.copy(confirmLbl = label) } }
        override fun onKeepScreenOn(on: Boolean) { MainActivityTools.setKeepScreen(act, on); ui = ui.copy(keepOn = on) }
        override fun onWhatsAppDraftUpdate(replyId: String, message: String) { HumayraNotificationService.sendReplyNow(act, replyId, message) }
        override fun onPreviewHtml(title: String, html: String) = act.runOnUiThread { MainActivityTools.previewHtml(act, title, html) }
        override fun onDownloadAsset(kind: String) = MainActivityTools.download(act, cfg, kind, { ui = ui.copy(status = it) }) { f -> ctrl.loadFile(f, AvatarSourceKind.TECHNICAL_SAMPLE) }
    }
    fun destroy() { sr?.destroy(); tts?.shutdown() }
}
