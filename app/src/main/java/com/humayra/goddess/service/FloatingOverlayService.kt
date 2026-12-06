package com.humayra.goddess.service

import android.annotation.SuppressLint
import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
import android.graphics.*
import android.os.*
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.*
import android.widget.*
import androidx.core.app.NotificationCompat
import com.humayra.goddess.*
import com.humayra.goddess.actions.ActionCallbacks
import com.humayra.goddess.storage.AppConfig
import com.humayra.goddess.ui.MainActivity
import kotlinx.coroutines.*
import kotlin.math.abs

class FloatingOverlayService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var wm: WindowManager
    private var bubbleView: View? = null; private var cardView: View? = null
    private lateinit var bLp: WindowManager.LayoutParams; private lateinit var cLp: WindowManager.LayoutParams
    private var tts: TextToSpeech? = null; private var ttsReady = false; private var sr: SpeechRecognizer? = null
    private var replyTv: TextView? = null; private var modeBtn: Button? = null; private var muteBtn: Button? = null
    private var inputEt: EditText? = null; private var confirmRow: LinearLayout? = null; private var confirmTv: TextView? = null
    private var pendingConfirm: (() -> Unit)? = null; private var muted = false; private var driftJob: Job? = null
    private var dx = 4; private var dy = 3
    private fun b(t: String, f: () -> Unit) = OverlayHelper.btn(this, t, f)
    override fun onBind(i: Intent?): IBinder? = null
    override fun onCreate() {
        super.onCreate(); isRunning = true; val cfg = AppConfig(this)
        val pi = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(this, HumayraApp.CH_CARE).setSmallIcon(R.drawable.ic_humayra_emblem)
            .setContentTitle("${cfg.companionName} (${cfg.overlayMode})").setContentText("Overlay • Tap to open").setContentIntent(pi).build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(403, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE) else startForeground(403, n)
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        tts = TextToSpeech(this) { ttsReady = it == TextToSpeech.SUCCESS }
        setupBubble(); setupCard(); applyCfg(); startDrift()
    }
    private fun applyCfg() {
        val c = AppConfig(this); val b = OverlayHelper.safeBounds(this, wm); val sz = (OverlayHelper.dp(this, 54) * c.overlayScale.coerceIn(0.7f, 1.4f)).toInt()
        bLp.width = sz; bLp.height = sz; bubbleView?.alpha = c.overlayAlpha.coerceIn(0.35f, 1f)
        cardView?.alpha = c.overlayAlpha.coerceIn(0.45f, 1f); modeBtn?.text = c.overlayMode
        if (c.overlayMovement == "DOCK") bLp.x = if (bLp.x < b.centerX()) b.left else (b.right - sz).coerceAtLeast(b.left)
        OverlayHelper.clamp(bLp, b); bubbleView?.let { runCatching { wm.updateViewLayout(it, bLp) } }
        toggleExpand(c.overlayMode == "TALK")
    }
    private fun startDrift() {
        driftJob?.cancel(); driftJob = scope.launch {
            while (isActive) {
                val c = AppConfig(this@FloatingOverlayService); delay(if (c.overlayLowPowerFps) 1100L else 180L)
                if (c.overlayMovement == "DRIFT" && c.overlayMode == "MINI" && bubbleView?.visibility == View.VISIBLE) {
                    val b = OverlayHelper.safeBounds(this@FloatingOverlayService, wm); bLp.x += dx; bLp.y += dy
                    if (bLp.x <= b.left || bLp.x >= b.right - bLp.width) dx = -dx
                    if (bLp.y <= b.top || bLp.y >= b.bottom - bLp.height) dy = -dy
                    OverlayHelper.clamp(bLp, b); bubbleView?.let { runCatching { wm.updateViewLayout(it, bLp) } }
                }
            }
        }
    }
    @SuppressLint("ClickableViewAccessibility")
    private fun setupBubble() {
        val p = OverlayHelper.dp(this, 8); val s = OverlayHelper.dp(this, 54)
        val iv = ImageView(this).apply { setImageResource(R.drawable.ic_humayra_emblem); setPadding(p, p, p, p); background = OverlayHelper.bg(this@FloatingOverlayService, "#E6131822", 0f, true) }
        val y0 = OverlayHelper.dp(this, 110)
        bLp = WindowManager.LayoutParams(s, s, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.TOP or Gravity.START; x = p; y = y0 }
        var sx = 0f; var sy = 0f; var ix = 0; var iy = 0; var mv = false
        iv.setOnTouchListener { _, e -> when (e.action) {
            MotionEvent.ACTION_DOWN -> { sx = e.rawX; sy = e.rawY; ix = bLp.x; iy = bLp.y; mv = false; true }
            MotionEvent.ACTION_MOVE -> { val ddx = (e.rawX - sx).toInt(); val ddy = (e.rawY - sy).toInt(); if (abs(ddx) > 8 || abs(ddy) > 8) { mv = true; bLp.x = ix + ddx; bLp.y = iy + ddy; OverlayHelper.clamp(bLp, OverlayHelper.safeBounds(this, wm)); wm.updateViewLayout(iv, bLp) }; true }
            MotionEvent.ACTION_UP -> { if (!mv) toggleExpand(true) else if (AppConfig(this).overlayMovement == "DOCK") { val b = OverlayHelper.safeBounds(this, wm); bLp.x = if (bLp.x < b.centerX()) b.left else (b.right - bLp.width).coerceAtLeast(b.left); wm.updateViewLayout(iv, bLp) }; true }
            else -> false
        } }
        bubbleView = iv; wm.addView(iv, bLp)
    }
    private fun setupCard() {
        val c = AppConfig(this); val p12 = OverlayHelper.dp(this, 12); val p10 = OverlayHelper.dp(this, 10)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(p12, p10, p12, p10); background = OverlayHelper.bg(this@FloatingOverlayService, "#F0131822", OverlayHelper.dp(this@FloatingOverlayService, 18).toFloat()) }
        val hdr = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val tt = TextView(this).apply { text = c.companionName; setTextColor(Color.WHITE); textSize = 14f; layoutParams = LinearLayout.LayoutParams(0, -2, 1f) }
        modeBtn = b(c.overlayMode) { cycleMode() }; muteBtn = b("🔊") { muted = !muted; if (muted) tts?.stop(); muteBtn?.text = if (muted) "🔇" else "🔊" }
        listOf(tt, modeBtn!!, muteBtn!!, b("—") { toggleExpand(false) }, b("✕") { stopSelf() }).forEach { hdr.addView(it) }
        val p6 = OverlayHelper.dp(this, 6)
        replyTv = TextView(this).apply { text = "Mini/Talk/Focus Ready"; setTextColor(Color.parseColor("#E2E8F0")); textSize = 13f; maxLines = 6; setPadding(0, p6, 0, p6) }
        confirmTv = TextView(this).apply { setTextColor(Color.parseColor("#F59E0B")); textSize = 12f; layoutParams = LinearLayout.LayoutParams(0, -2, 1f) }
        confirmRow = LinearLayout(this).apply { visibility = View.GONE; addView(confirmTv); addView(b("✅") { pendingConfirm?.invoke(); pendingConfirm = null; confirmRow?.visibility = View.GONE }); addView(b("❌") { pendingConfirm = null; confirmRow?.visibility = View.GONE }) }
        val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        inputEt = EditText(this).apply { hint = "Command..."; setHintTextColor(Color.GRAY); setTextColor(Color.WHITE); textSize = 13f; layoutParams = LinearLayout.LayoutParams(0, -2, 1f) }
        val send = b("➤") { val t = inputEt?.text?.toString()?.trim().orEmpty(); if (t.isNotEmpty()) { inputEt?.setText(""); askOverlay(t, null) } }
        listOf(b("👁") { watchNow() }, inputEt!!, b("🎤") { sr = OverlayHelper.startMicSafe(this, sr, { replyTv?.text = it }) { askOverlay(it, null) } }, send).forEach { row.addView(it) }
        listOf(hdr, replyTv!!, confirmRow!!, row).forEach { root.addView(it) }
        val topY = OverlayHelper.safeBounds(this, wm).top + OverlayHelper.dp(this, 16)
        cLp = WindowManager.LayoutParams(OverlayHelper.dp(this, 310), -2, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; y = topY }
        cardView = root; root.visibility = View.GONE; wm.addView(root, cLp)
    }
    private fun toggleExpand(show: Boolean) {
        bubbleView?.visibility = if (show) View.GONE else View.VISIBLE; cardView?.visibility = if (show) View.VISIBLE else View.GONE
        if (show && AppConfig(this).overlayMode == "FOCUS") replyTv?.text = "Focus Mode: Quiet (only approved alerts)"
    }
    private fun cycleMode() {
        val c = AppConfig(this); c.overlayMode = when (c.overlayMode) { "MINI" -> "TALK"; "TALK" -> "FOCUS"; else -> "MINI" }
        modeBtn?.text = c.overlayMode; if (c.overlayMode == "FOCUS") { tts?.stop(); toggleExpand(false) } else toggleExpand(c.overlayMode == "TALK")
    }
    private fun watchNow() = OverlayHelper.watchSafe(this, { replyTv?.text = it }) { m, b -> askOverlay(m, b) }
    private fun askOverlay(msg: String, img: ByteArray?) {
        replyTv?.text = "Thinking..."
        scope.launch { OverlayHelper.runQuery(this@FloatingOverlayService, msg, img, ovCbs(), { replyTv?.text = it }) { OverlayHelper.speakSafe(this@FloatingOverlayService, tts, ttsReady, muted, it) { w -> replyTv?.append("\n$w") } } }
    }
    private fun ovCbs() = object : ActionCallbacks {
        override fun onPose(pose: String) {}
        override fun onWatchScreen(prompt: String) = watchNow()
        override fun onConfirmRequired(label: String, executeConfirmed: () -> Unit) { confirmTv?.text = label; pendingConfirm = executeConfirmed; confirmRow?.visibility = View.VISIBLE }
        override fun onWhatsAppDraftUpdate(replyId: String, message: String) {}
        override fun onPreviewHtml(title: String, html: String) {}
        override fun onDownloadAsset(kind: String) {}
    }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_REFRESH) { applyCfg(); startDrift() }
        return START_STICKY
    }
    override fun onDestroy() {
        isRunning = false; driftJob?.cancel(); scope.cancel(); sr?.destroy(); tts?.shutdown()
        bubbleView?.let { runCatching { wm.removeView(it) } }; cardView?.let { runCatching { wm.removeView(it) } }; super.onDestroy()
    }
    companion object { @Volatile var isRunning = false; const val ACTION_REFRESH = "com.humayra.goddess.OVERLAY_REFRESH" }
}
