package com.humayra.goddess.ai

import android.Manifest
import android.content.*
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.speech.tts.*
import androidx.core.content.ContextCompat
import com.humayra.goddess.shizuku.ShizukuBridge
import com.humayra.goddess.storage.AppConfig
import java.util.Calendar

enum class VoiceAuditState { VERIFIED_FEMALE, UNVERIFIED_ONLY, MISSING_LANG_VOICE, ENGINE_NOT_READY }
data class VoiceAuditInfo(val state: VoiceAuditState, val voiceName: String, val lang: String, val summaryBn: String, val hintBn: String)
data class PermissionSnapshot(val mic: Boolean, val notif: Boolean, val overlay: Boolean, val accService: Boolean, val accOptIn: Boolean, val cloudConsent: Boolean, val cloudTargets: Int, val shizuku: Boolean)
object PrivacyVoiceGuard {
    private val fem = listOf("bnf","bn-in-language","bn-bd-language","ahp","cxx","ena","enc","en-in-language","hia","hif","cfn","hi-in-language","sfg","tpf","iob","iog","fis","female","-f-","_f_")
    private val mal = listOf("ban","bin","bnm","bnx","iom","iol","tpd","hid","hie","end","ene","rjs","gbb","gbd","sfb","aub","aud","male","-m-","_m_","#male")
    fun isMaleVoice(v: Voice): Boolean { val n = v.name.lowercase(); return mal.any { n.contains(it) } || v.features?.any { it.contains("male", true) && !it.contains("female", true) } == true }
    fun isVerifiedFemale(v: Voice): Boolean { val n = v.name.lowercase(); return !isMaleVoice(v) && (fem.any { n.contains(it) } || v.features?.any { it.contains("female", true) } == true) }
    fun targetLangCode(vl: String) = when (vl.uppercase()) { "BANGLA" -> "bn"; "HINDI" -> "hi"; "BANGLISH", "ENGLISH" -> "en"; else -> "" }
    fun speechLangTag(vl: String) = when (vl.uppercase()) { "HINDI" -> "hi-IN"; "BANGLISH" -> "en-IN"; "ENGLISH" -> "en-US"; else -> "bn-BD" }
    fun auditVoice(tts: TextToSpeech?, cfg: AppConfig): VoiceAuditInfo {
        val lc = targetLangCode(cfg.voiceLang)
        if (tts == null) return VoiceAuditInfo(VoiceAuditState.ENGINE_NOT_READY, "", cfg.voiceLang, "TTS প্রস্তুত নয়", "TTS সেটিংস দেখুন")
        val all = runCatching { tts.voices.orEmpty() }.getOrDefault(emptySet())
        val pref = cfg.preferredVoiceName.takeIf { it.isNotBlank() }?.let { p -> all.firstOrNull { it.name == p } }
        if (pref != null) return when {
            isMaleVoice(pref) -> VoiceAuditInfo(VoiceAuditState.MISSING_LANG_VOICE, pref.name, cfg.voiceLang, "Male voice selected", "Female voice নিন")
            isVerifiedFemale(pref) -> VoiceAuditInfo(VoiceAuditState.VERIFIED_FEMALE, pref.name, cfg.voiceLang, "Verified Female", pref.name)
            else -> VoiceAuditInfo(VoiceAuditState.UNVERIFIED_ONLY, pref.name, cfg.voiceLang, "Unverified voice", "Female যাচাই করুন")
        }
        val sc = all.filter { lc.isBlank() || it.locale.language == lc }
        sc.filter { isVerifiedFemale(it) }.maxByOrNull { it.quality }?.let {
            return VoiceAuditInfo(VoiceAuditState.VERIFIED_FEMALE, it.name, cfg.voiceLang, "Auto Female Ready", it.name)
        }
        val st = if (sc.any { !isMaleVoice(it) }) VoiceAuditState.UNVERIFIED_ONLY else VoiceAuditState.MISSING_LANG_VOICE
        return VoiceAuditInfo(st, "", cfg.voiceLang, "Female voice missing", "Install/select TTS female voice")
    }
    fun openTtsSettings(ctx: Context) {
        val acts = listOf(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA, "com.android.settings.TTS_SETTINGS", Settings.ACTION_SETTINGS)
        acts.forEach { a -> runCatching { ctx.startActivity(Intent(a).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return } }
    }
    fun isOverlayBlockedApp(cfg: AppConfig, pkg: String?): Boolean =
        !pkg.isNullOrBlank() && cfg.overlayBlacklistRaw.split(",").any { it.trim().equals(pkg, true) }
    fun isQuietNow(cfg: AppConfig, hr: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): Boolean {
        val s = cfg.quietStartHr; val e = cfg.quietEndHr
        return if (s == e) false else if (s < e) hr in s until e else hr >= s || hr < e
    }
    fun snapshot(ctx: Context, cfg: AppConfig = AppConfig(ctx)): PermissionSnapshot {
        val mic = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val notif = Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        val ov = Settings.canDrawOverlays(ctx)
        val accSvc = runCatching {
            Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty().contains(ctx.packageName)
        }.getOrDefault(false)
        return PermissionSnapshot(mic, notif, ov, accSvc, cfg.accessibilityOptIn, cfg.cloudConsentGranted, CloudAiClient.availableTargets(cfg).size, ShizukuBridge.hasPermission())
    }
}
