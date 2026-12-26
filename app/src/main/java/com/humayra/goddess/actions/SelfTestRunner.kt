package com.humayra.goddess.actions

import android.content.Context
import android.media.audiofx.NoiseSuppressor
import android.speech.tts.TextToSpeech
import com.humayra.goddess.ai.*
import com.humayra.goddess.avatar.FilamentAvatarController
import com.humayra.goddess.security.*
import com.humayra.goddess.storage.*
import java.io.File
object SelfTestRunner {
    suspend fun runAll(ctx: Context, tts: TextToSpeech?, ctrl: FilamentAvatarController?): String {
        val cfg = AppConfig(ctx); val out = mutableListOf<String>()
        val encOk = runCatching { val c = CryptoVault.encrypt("humayra_ok"); c.startsWith("HV1:") && CryptoVault.decrypt(c) == "humayra_ok" }.getOrDefault(false)
        out.add("${if (encOk) "✅" else "❌"} CryptoVault AES-256")
        val fOk = runCatching {
            val w = UniversalFileAndMcpTools.fileOp(ctx, "write", "_selftest.txt", "ok_77", "", dummyCb())
            val r = UniversalFileAndMcpTools.fileOp(ctx, "read", "_selftest.txt", "", "", dummyCb())
            File(File(ctx.filesDir, "workspace"), "_selftest.txt").delete()
            w.startsWith("✅") && r == "ok_77"
        }.getOrDefault(false)
        out.add("${if (fOk) "✅" else "❌"} Workspace File I/O")
        val pOk = ActionParser.parse("Hi [[SPOKEN: হ্যালো]] [[ACTIONS:[{\"type\":\"volume\",\"level_percent\":50}]]]")
        val dOk = DirectCommandRouter.matchQuick(ctx, "volume 50").isNotEmpty()
        out.add("${if (pOk.actions.size == 1 && pOk.voiceText == "হ্যালো" && dOk) "✅" else "❌"} Parser & Direct Router")
        val snap = PrivacyVoiceGuard.snapshot(ctx, cfg); val va = PrivacyVoiceGuard.auditVoice(tts, cfg)
        out.add("${if (snap.mic) "✅" else "⚠️"} Mic • ${if (snap.shizuku) "✅" else "⚠️"} Shizuku • ${if (snap.accOptIn && snap.accService) "✅" else "⚠️"} Acc")
        out.add("${if (va.state == VoiceAuditState.VERIFIED_FEMALE) "✅" else "⚠️"} Female TTS (${va.summaryBn})")
        out.add("${if (NoiseSuppressor.isAvailable()) "✅" else "⚠️"} Hardware NoiseSuppressor")
        val st = ctrl?.status?.value
        val hasStageHtml = runCatching { ctx.assets.open("humayra_stage.html").close(); true }.getOrDefault(false)
        val hasVrmJs = runCatching { ctx.assets.list("js")?.contains("three-vrm.min.js") == true }.getOrDefault(false)
        out.add("${if (hasStageHtml && hasVrmJs) "✅" else "❌"} WebVRM Engine (html=$hasStageHtml, js=$hasVrmJs)")
        out.add("${if (st?.loaded == true) "✅" else "⚠️"} 3D Avatar: ${st?.label ?: "None"}")
        val net = HybridBrain.isOnline(ctx); val keys = CloudAiClient.availableTargets(cfg).size
        out.add("${if (net && cfg.cloudConsentGranted && keys > 0) "✅" else "⚠️"} Cloud AI: Net=$net, Consent=${cfg.cloudConsentGranted}, Keys=$keys")
        val wr = if (net) WebResearchAndComms.researchOnline("Bangladesh") else "Offline"
        out.add("${if (wr.startsWith("🌐")) "✅" else "⚠️"} Web Research: ${wr.take(45)}")
        return out.joinToString("\n")
    }
    private fun dummyCb() = object : ActionCallbacks {
        override fun onPose(pose: String) {}
        override fun onWatchScreen(prompt: String) {}
        override fun onConfirmRequired(label: String, executeConfirmed: () -> Unit) {}
        override fun onWhatsAppDraftUpdate(replyId: String, message: String) {}
        override fun onPreviewHtml(title: String, html: String) {}
        override fun onDownloadAsset(kind: String) {}
    }
}
