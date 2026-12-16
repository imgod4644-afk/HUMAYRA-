package com.humayra.goddess.ui

import android.content.Context
import android.speech.tts.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.humayra.goddess.ai.*
import com.humayra.goddess.storage.AppConfig
import java.util.Locale
@Composable
fun SettingsVoicePage(ctx: Context, cfg: AppConfig, tts: TextToSpeech?, onSaved: () -> Unit) {
    var vLang by remember { mutableStateOf(cfg.voiceLang) }
    var cLang by remember { mutableStateOf(cfg.captionLang) }
    var prefV by remember { mutableStateOf(cfg.preferredVoiceName) }
    var pitch by remember { mutableFloatStateOf(cfg.ttsPitch) }
    var speed by remember { mutableFloatStateOf(cfg.ttsSpeed) }
    var readAloud by remember { mutableStateOf(cfg.readAloud) }
    var handsFree by remember { mutableStateOf(cfg.handsFreeLoop) }
    var voices by remember { mutableStateOf(VoiceHelper.getVoicesForPicker(tts)) }
    LaunchedEffect(tts, vLang) { voices = VoiceHelper.getVoicesForPicker(tts); kotlinx.coroutines.delay(700); if (voices.isEmpty()) voices = VoiceHelper.getVoicesForPicker(tts) }
    val audit = remember(tts, vLang, prefV) { cfg.voiceLang = vLang; cfg.preferredVoiceName = prefV; PrivacyVoiceGuard.auditVoice(tts, cfg) }
    val ac = when (audit.state) {
        VoiceAuditState.VERIFIED_FEMALE -> STheme.Good; VoiceAuditState.UNVERIFIED_ONLY -> STheme.Warn; else -> STheme.Danger
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SCard("LANGUAGE & HINDI CAPTION LOCK", "Hindi voice uses Bangla/English captions only (no Devanagari).") {
            SChips("Spoken Voice Language", listOf("AUTO", "BANGLA", "BANGLISH", "ENGLISH", "HINDI"), vLang) { vLang = it; cfg.voiceLang = it; onSaved() }
            SChips("Caption Language", listOf("BANGLA", "ENGLISH"), cLang) { cLang = it; cfg.captionLang = it; onSaved() }
            if (vLang == "HINDI") Text("Hindi mode: speaks Hindi, caption in $cLang.", color = STheme.Accent, fontSize = 12.sp)
        }
        SCard("VERIFIED FEMININE VOICE CHECK", "Never falls back silently to male/robotic voice.") {
            Text("${audit.summaryBn} • ${audit.hintBn}", color = ac, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            SBtn("Install / Select TTS Female Voice", primary = audit.state != VoiceAuditState.VERIFIED_FEMALE) { PrivacyVoiceGuard.openTtsSettings(ctx) }
            SBtn("Auto Verified Female Voice", primary = prefV.isBlank()) { prefV = ""; cfg.preferredVoiceName = ""; onSaved() }
            voices.take(16).forEach { v: Voice ->
                val badge = if (PrivacyVoiceGuard.isVerifiedFemale(v)) "Female" else "Unverified"
                val mk = if (v.name == prefV) "✅ " else ""
                SBtn("$mk${v.locale.displayLanguage} (${v.locale.country}) • $badge • ${v.name.takeLast(12)}") {
                    prefV = v.name; cfg.preferredVoiceName = v.name; onSaved()
                    if (tts != null && !PrivacyVoiceGuard.isMaleVoice(v)) {
                        val s = if (v.locale.language == "bn") "হ্যালো! আমি হুমায়রা।" else if (v.locale.language == "hi") "नमस्ते, मैं हुमायरा हूँ।" else "Hello, I am Humayra."
                        tts.voice = v; tts.language = v.locale; tts.setPitch(pitch); tts.setSpeechRate(speed)
                        tts.speak(s, TextToSpeech.QUEUE_FLUSH, null, "test_v")
                    }
                }
            }
        }
        SCard("SPEECH TUNING & MODE", "Verified device TTS active. Neural cloud TTS not enabled.") {
            SSlider("Voice Pitch", pitch, 0.85f..1.30f, { String.format(Locale.US, "%.2fx", it) }) { pitch = it; cfg.ttsPitch = it; onSaved() }
            SSlider("Voice Speed", speed, 0.80f..1.25f, { String.format(Locale.US, "%.2fx", it) }) { speed = it; cfg.ttsSpeed = it; onSaved() }
            SToggle("Read Replies Aloud", null, readAloud) { readAloud = it; cfg.readAloud = it; onSaved() }
            SToggle("Continuous Hands-Free Loop", "Active visible voice sessions only", handsFree) { handsFree = it; cfg.handsFreeLoop = it; onSaved() }
        }
    }
}
