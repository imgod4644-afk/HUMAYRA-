package com.humayra.goddess.ai

import android.content.Context
import android.net.*
import com.humayra.goddess.actions.FuzzyMatch
import com.humayra.goddess.security.CyberShield
import com.humayra.goddess.service.HumayraAccessibilityService
import com.humayra.goddess.storage.*
import com.humayra.goddess.telemetry.PhoneDoctorTelemetry
import java.io.File

object HybridBrain {
    fun isOnline(ctx: Context): Boolean {
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        return cm.getNetworkCapabilities(cm.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    }
    suspend fun ask(ctx: Context, userMessage: String, imageBytes: ByteArray? = null, onDelta: (String) -> Unit = {}): Pair<String, String> {
        val cfg = AppConfig(ctx); if (!cfg.masterEnabled) return "Master Switch OFF আছে — ওপরে ON চাপুন।" to "Standby"
        SelfGuardian.autoHeal(ctx); SelfGuardian.learnFromUser(ctx, userMessage)
        val mem = MemoryStore(ctx); val tele = PhoneDoctorTelemetry.collect(ctx, false).toPromptSummary(); val diag = SelfGuardian.briefStatus(ctx)
        val rawScr = if (cfg.accessibilityOptIn) HumayraAccessibilityService.getActiveScreenSummary() else "Accessibility OFF"
        val hist = mem.getHistory(); val apps = FuzzyMatch.installedSummary(ctx, 18)
        val wantCloud = cfg.brainMode == "ONLINE" || (cfg.brainMode == "HYBRID" && isOnline(ctx) && CloudAiClient.availableTargets(cfg).isNotEmpty())
        if (wantCloud && !cfg.cloudConsentGranted && cfg.brainMode == "ONLINE") {
            return "🔒 Online Cloud ব্যবহারের আগে Settings > AI Brain থেকে Cloud Privacy Consent দিন।" to "Consent Needed"
        }
        if (wantCloud && cfg.cloudConsentGranted) {
            val cScr = if (cfg.strictCloudPrivacy) "Hidden" else if (cfg.piiRedaction) CyberShield.redactPii(rawScr) else rawScr
            val cEv = if (cfg.strictCloudPrivacy) emptyList() else MemoryStore.recentEvents.map { CyberShield.redactPii(it) }
            val cMsg = if (cfg.piiRedaction) CyberShield.redactPii(userMessage) else userMessage
            val cMem = if (cfg.strictCloudPrivacy) emptyList() else mem.getMemories()
            val sys = HumayraPromptBuilder.buildSystemPrompt(cfg, cMem, tele, cScr, diag, cEv, false, apps)
            val res = CloudAiClient.chat(cfg, sys, if (cfg.decoyActive) emptyList() else hist, cMsg, imageBytes, onDelta)
            if (res.isSuccess) return res.getOrThrow().let { it.first to "Online (${it.second})" }
            if (cfg.brainMode == "ONLINE") return "Cloud Error: ${res.exceptionOrNull()?.message}" to "Online Error"
        }
        val lSys = HumayraPromptBuilder.buildSystemPrompt(cfg, mem.getMemories(), tele, rawScr, diag, MemoryStore.recentEvents.toList(), true, apps)
        if (imageBytes != null) return LocalLlamaEngine.analyzeImage(cfg.localVisionModelPath, cfg.localVisionMmprojPath, imageBytes, userMessage, cfg.ecoMode, onDelta) to "Offline Vision"
        if (!File(cfg.localTextModelPath).exists()) return offlineCoreReply(ctx, cfg, userMessage, tele) to "Offline Core"
        val ctxBlock = hist.takeLast(2).joinToString("\n") { "${it.role}: ${it.text}" }
        return LocalLlamaEngine.generateText(cfg.localTextModelPath, lSys, ctxBlock, userMessage, cfg.ecoMode, onDelta) to "Offline Local"
    }
    private fun offlineCoreReply(ctx: Context, cfg: AppConfig, q: String, tele: String): String {
        val low = q.lowercase()
        return when {
            low.contains("hello") || low.contains("hi") || low.contains("কেমন") -> "হ্যালো ${cfg.userName}! আমি অফলাইনে প্রস্তুত। কমান্ড দাও বা Settings থেকে .gguf নামাও।"
            low.contains("battery") || low.contains("status") || low.contains("ফোন") -> "📱 লাইভ স্ট্যাটাস: $tele"
            else -> "অফলাইন .gguf মডেল সিলেক্ট করা নেই। তবে অ্যাপ খোলা, ভলিউম, রিমাইন্ডার, টর্চ ও শর্টকাট অফলাইনেই চলবে।"
        }
    }
    suspend fun draftWhatsAppReply(ctx: Context, sender: String, msg: String, isGroup: Boolean): String {
        val cfg = AppConfig(ctx); if (!cfg.masterEnabled || !cfg.cloudConsentGranted) return ""
        val clean = if (cfg.piiRedaction) CyberShield.redactPii(msg) else msg
        return ask(ctx, "WhatsApp ${if (isGroup) "group" else "personal"} msg from '$sender': \"$clean\". Short reply ONLY.").first.replace(Regex("\\[\\[ACTIONS:[\\s\\S]*?]]"), "").trim().take(280)
    }
    fun stopAll() = LocalLlamaEngine.cancel()
}
