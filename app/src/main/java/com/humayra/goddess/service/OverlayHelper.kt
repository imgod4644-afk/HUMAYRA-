package com.humayra.goddess.service

import android.Manifest
import android.content.*
import android.content.pm.PackageManager
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.*
import android.speech.*
import android.speech.tts.TextToSpeech
import android.util.TypedValue
import android.view.*
import android.widget.Button
import androidx.core.content.ContextCompat
import com.humayra.goddess.actions.*
import com.humayra.goddess.ai.*
import com.humayra.goddess.storage.*

object OverlayHelper {
    fun dp(c: Context, v: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), c.resources.displayMetrics).toInt()
    fun btn(c: Context, t: String, f: () -> Unit) = Button(c).apply { text = t; textSize = 11f; setOnClickListener { f() } }
    fun bg(c: Context, hex: String, r: Float, oval: Boolean = false) = GradientDrawable().apply {
        shape = if (oval) GradientDrawable.OVAL else GradientDrawable.RECTANGLE
        if (!oval) cornerRadius = r; setColor(Color.parseColor(hex)); setStroke(dp(c, 1), Color.parseColor("#7C9CFF"))
    }
    fun safeBounds(c: Context, wm: WindowManager): Rect {
        if (Build.VERSION.SDK_INT >= 30) {
            val m = wm.currentWindowMetrics
            val i = m.windowInsets.getInsetsIgnoringVisibility(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            return Rect(i.left + dp(c, 8), i.top + dp(c, 8), (m.bounds.width() - i.right - dp(c, 8)).coerceAtLeast(dp(c, 140)), (m.bounds.height() - i.bottom - dp(c, 8)).coerceAtLeast(dp(c, 200)))
        }
        val d = c.resources.displayMetrics; return Rect(dp(c, 8), dp(c, 36), d.widthPixels - dp(c, 8), d.heightPixels - dp(c, 56))
    }
    fun clamp(lp: WindowManager.LayoutParams, b: Rect) {
        lp.x = lp.x.coerceIn(b.left, (b.right - lp.width).coerceAtLeast(b.left))
        lp.y = lp.y.coerceIn(b.top, (b.bottom - lp.height).coerceAtLeast(b.top))
    }
    fun speakSafe(ctx: Context, tts: TextToSpeech?, ready: Boolean, muted: Boolean, t: String, warn: (String) -> Unit) {
        val c = AppConfig(ctx); if (muted || !c.readAloud || c.overlayMode == "FOCUS") return
        val sp = VoiceHelper.cleanForSpeech(t); if (sp.isBlank()) return
        if (!ready) { warn("⚠️ TTS not ready"); return }
        val audit = PrivacyVoiceGuard.auditVoice(tts, c)
        val ok = VoiceHelper.applyFemaleVoice(tts, sp, c.ttsPitch, c.ttsSpeed, c.preferredVoiceName, c.voiceLang)
        if (!ok || audit.state == VoiceAuditState.MISSING_LANG_VOICE) { warn("⚠️ ${audit.summaryBn}: ${audit.hintBn}"); return }
        tts?.speak(sp, TextToSpeech.QUEUE_FLUSH, null, "ov")
    }
    fun watchSafe(ctx: Context, status: (String) -> Unit, ask: (String, ByteArray?) -> Unit) {
        val cfg = AppConfig(ctx); status("Capturing...")
        ScreenCaptureService.captureBestFrame(ctx, "Analyze screen") { b ->
            val accOk = cfg.accessibilityOptIn && HumayraAccessibilityService.activeScreenText.isNotBlank()
            if (b == null && !accOk) status("Enable Screen Capture or Privacy > Accessibility first.")
            else ask("Summarize screen briefly.", b)
        }
    }
    suspend fun runQuery(ctx: Context, msg: String, img: ByteArray?, cbs: ActionCallbacks, reply: (String) -> Unit, speakFn: (String) -> Unit) {
        val q = if (img == null) DirectCommandRouter.matchQuick(ctx, msg) else emptyList()
        if (q.isNotEmpty()) {
            val logs = ActionExecutor.executeAll(ctx, q, cbs)
            val sp = logs.firstOrNull { it.startsWith("❌") || it.startsWith("⚠️") } ?: "Done!"
            reply("$sp\n${logs.joinToString(" | ")}"); speakFn(sp); return
        }
        val (raw, eng) = HybridBrain.ask(ctx, msg, img)
        val p = ActionParser.parse(raw); reply("[$eng] ${p.spokenText}")
        MemoryStore(ctx).apply { appendHistory("user", msg); appendHistory("assistant", p.spokenText) }
        speakFn(p.voiceText)
        if (p.actions.isNotEmpty()) ActionExecutor.executeAll(ctx, p.actions, cbs)
    }
    fun startMicSafe(ctx: Context, old: SpeechRecognizer?, st: (String) -> Unit, onTxt: (String) -> Unit): SpeechRecognizer? {
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            st("⚠️ Grant Mic permission in Privacy Center"); return null
        }
        val tag = PrivacyVoiceGuard.speechLangTag(AppConfig(ctx).voiceLang)
        return runCatching { old?.destroy(); SpeechRecognizer.createSpeechRecognizer(ctx).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(p0: Bundle?) = st("Listening...")
                override fun onResults(b: Bundle?) { b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let(onTxt) }
                override fun onError(e: Int) = st("Mic ready ($e)")
                override fun onBeginningOfSpeech() {} override fun onRmsChanged(v: Float) {} override fun onBufferReceived(p0: ByteArray?) {}
                override fun onEndOfSpeech() {} override fun onPartialResults(p0: Bundle?) {} override fun onEvent(p0: Int, p1: Bundle?) {}
            })
            startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE, tag))
        } }.getOrElse { st("Mic error: ${it.message}"); null }
    }
}
