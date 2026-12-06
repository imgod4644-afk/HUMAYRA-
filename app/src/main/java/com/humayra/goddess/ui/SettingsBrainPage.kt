package com.humayra.goddess.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.humayra.goddess.ai.CloudAiClient
import com.humayra.goddess.storage.AppConfig
import java.io.File
@Composable
fun SettingsBrainPage(cfg: AppConfig, cb: SettingsCallbacks, onSaved: () -> Unit) {
    var mode by remember { mutableStateOf(cfg.brainMode) }
    var consent by remember { mutableStateOf(cfg.cloudConsentGranted) }
    var strict by remember { mutableStateOf(cfg.strictCloudPrivacy) }
    var pii by remember { mutableStateOf(cfg.piiRedaction) }
    var prov by remember { mutableStateOf(cfg.cloudProvider) }
    var uniKey by remember { mutableStateOf("") }
    var gemK by remember { mutableStateOf(cfg.geminiApiKey) }
    var gemM by remember { mutableStateOf(cfg.geminiModel) }
    var orK by remember { mutableStateOf(cfg.openrouterApiKey) }
    var orM by remember { mutableStateOf(cfg.openrouterModel) }
    var grqK by remember { mutableStateOf(cfg.groqApiKey) }
    var oaiK by remember { mutableStateOf(cfg.openaiApiKey) }
    var council by remember { mutableStateOf(cfg.councilMode) }
    var unc by remember { mutableStateOf(cfg.uncensoredMode) }
    var eco by remember { mutableStateOf(cfg.ecoMode) }
    var cName by remember { mutableStateOf(cfg.companionName) }
    var uName by remember { mutableStateOf(cfg.userName) }
    var vibe by remember { mutableStateOf(cfg.vibePreset) }
    var cPrompt by remember { mutableStateOf(cfg.customPrompt) }
    val targets = remember(gemK, orK, grqK, oaiK) { CloudAiClient.availableTargets(cfg).size }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SCard("CLOUD PRIVACY CONSENT GATE", "No spoken text or memory leaves device without explicit consent.") {
            SChips("Brain Mode", listOf("OFFLINE", "HYBRID", "ONLINE"), mode) { mode = it; cfg.brainMode = it; onSaved() }
            val cTxt = if (consent) "Cloud Consent GRANTED ($targets API targets)" else "Cloud Consent OFF — Offline Protected"
            Text(cTxt, color = if (consent) STheme.Good else STheme.Warn, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            SToggle("Allow Cloud AI Requests", "Only with selected provider & PII masking", consent) { consent = it; cfg.cloudConsentGranted = it; onSaved() }
            SToggle("Strict Cloud Privacy", "Hide screen context & memory from cloud", strict) { strict = it; cfg.strictCloudPrivacy = it; onSaved() }
            SToggle("PII Redaction", "Mask phone numbers, emails & keys", pii) { pii = it; cfg.piiRedaction = it; onSaved() }
        }
        SCard("1-KEY AUTO CONNECT & ENCRYPTED KEYS", "Keys stored encrypted via CryptoVault.") {
            SInput("Paste Any 1 Key (AIza / AQ. / sk-or- / gsk_ / sk-)", uniKey, true) { uniKey = it }
            SBtn("Detect & Save Key", primary = uniKey.isNotBlank()) {
                val k = uniKey.trim().removePrefix("Bearer").replace(Regex("\\s+"), "")
                if (k.isNotEmpty()) {
                    when {
                        k.startsWith("AIza") || k.startsWith("AQ.") -> { gemK = k; cfg.geminiApiKey = k; prov = "GEMINI" }
                        k.startsWith("gsk_") -> { grqK = k; cfg.groqApiKey = k; prov = "GROQ" }
                        k.startsWith("sk-or-") -> { orK = k; cfg.openrouterApiKey = k; prov = "OPENROUTER" }
                        else -> { oaiK = k; cfg.openaiApiKey = k; prov = "OPENAI" }
                    }
                    cfg.cloudProvider = prov; uniKey = ""; onSaved()
                }
            }
            SChips("Primary Provider", listOf("OPENROUTER", "GEMINI", "GROQ", "OPENAI"), prov) { prov = it; cfg.cloudProvider = it; onSaved() }
            SInput("Gemini Key", gemK, true) { gemK = it; cfg.geminiApiKey = it }
            SInput("Gemini Model", gemM) { gemM = it; cfg.geminiModel = it }
            SInput("OpenRouter Key", orK, true) { orK = it; cfg.openrouterApiKey = it }
            SInput("OpenRouter Model", orM) { orM = it; cfg.openrouterModel = it }
            SInput("Groq Key", grqK, true) { grqK = it; cfg.groqApiKey = it }
            SInput("OpenAI Key", oaiK, true) { oaiK = it; cfg.openaiApiKey = it }
            SToggle("JARVIS Council (Multi-API)", null, council) { council = it; cfg.councilMode = it; onSaved() }
            SToggle("Private Uncensored Mode", null, unc) { unc = it; cfg.uncensoredMode = it; onSaved() }
            SToggle("Gaming Eco Mode (6GB RAM)", null, eco) { eco = it; cfg.ecoMode = it; onSaved() }
        }
        SCard("OFFLINE GGUF & PERSONA", "Text: ${File(cfg.localTextModelPath).name.ifBlank { "None" }}") {
            SBtn("Download Llama-3.2-1B (.gguf)", true) { cb.onDownloadAsset("text_model") }
            SBtn("Download SmolVLM Vision") { cb.onDownloadAsset("vision_model") }
            SBtn("Pick Text .gguf") { cb.onPickTextGguf() }
            SBtn("Pick Vision .gguf") { cb.onPickVisionGguf() }
            SBtn("Pick .mmproj") { cb.onPickMmproj() }
            SInput("Companion Name", cName) { cName = it; cfg.companionName = it; onSaved() }
            SInput("Your Name", uName) { uName = it; cfg.userName = it; onSaved() }
            SChips("Vibe Preset", listOf("HUMAN_COMPANION", "JARVIS_TACTICAL", "GAMING_SQUAD"), vibe) { vibe = it; cfg.vibePreset = it; onSaved() }
            SInput("Custom Instructions", cPrompt) { cPrompt = it; cfg.customPrompt = it }
            SBtn("Save Brain & Keys", true) { onSaved() }
        }
    }
}
