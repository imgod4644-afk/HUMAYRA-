package com.humayra.goddess.ai

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.*
import android.media.audiofx.*
import androidx.core.content.ContextCompat
import com.humayra.goddess.storage.AppConfig
import kotlinx.coroutines.*
import java.io.ByteArrayOutputStream
import java.nio.*
import kotlin.math.*
object NoiseCanceledVoiceMic {
    private val wakeRx = Regex("^(?:hey\\s+|ok\\s+|hi\\s+|হেই\\s+)?(?:humayra|humaira|humu|হুমায়রা|হুমাইরা|হুমু)[,:\\s-]*(.*)$", RegexOption.IGNORE_CASE)
    fun stripWakeWord(raw: String): Pair<Boolean, String> { val m = wakeRx.find(raw.trim()); return if (m != null) true to m.groupValues[1].trim() else false to raw.trim() }
    fun canUseCloudStt(cfg: AppConfig) = cfg.cloudConsentGranted && CloudAiClient.availableTargets(cfg).any { it.prov == "GROQ" || it.prov == "GEMINI" }
    @SuppressLint("MissingPermission")
    suspend fun recordCleanWav(ctx: Context, maxMs: Long = 10_000L, onRms: (Float) -> Unit = {}): ByteArray? = withContext(Dispatchers.IO) {
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) return@withContext null
        val sr = 16000; val minB = AudioRecord.getMinBufferSize(sr, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT).coerceAtLeast(3200)
        val rec = AudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION, sr, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, minB * 2)
        if (rec.state != AudioRecord.STATE_INITIALIZED) { runCatching { rec.release() }; return@withContext null }
        val ns = runCatching { if (NoiseSuppressor.isAvailable()) NoiseSuppressor.create(rec.audioSessionId)?.apply { enabled = true } else null }.getOrNull()
        val aec = runCatching { if (AcousticEchoCanceler.isAvailable()) AcousticEchoCanceler.create(rec.audioSessionId)?.apply { enabled = true } else null }.getOrNull()
        val agc = runCatching { if (AutomaticGainControl.isAvailable()) AutomaticGainControl.create(rec.audioSessionId)?.apply { enabled = true } else null }.getOrNull()
        val pcm = ByteArrayOutputStream(); val buf = ShortArray(1600); val bb = ByteArray(3200)
        var heard = false; val t0 = System.currentTimeMillis(); var lastVoice = t0
        try {
            rec.startRecording()
            while (isActive && System.currentTimeMillis() - t0 < maxMs) {
                val n = rec.read(buf, 0, buf.size); if (n <= 0) continue
                var sum = 0.0; for (i in 0 until n) { val s = buf[i]; sum += s * s; bb[i * 2] = (s.toInt() and 0xFF).toByte(); bb[i * 2 + 1] = ((s.toInt() shr 8) and 0xFF).toByte() }
                pcm.write(bb, 0, n * 2); val rms = sqrt(sum / n); onRms((rms / 2500.0).toFloat().coerceIn(0f, 1f))
                val now = System.currentTimeMillis()
                if (rms > 380.0) { heard = true; lastVoice = now }
                else if (heard && now - lastVoice > 1150L) break else if (!heard && now - t0 > 4500L) break
            }
        } finally {
            runCatching { rec.stop(); rec.release() }; runCatching { ns?.release() }; runCatching { aec?.release() }; runCatching { agc?.release() }
        }
        if (!heard || pcm.size() < 3200) null else pcmToWav(pcm.toByteArray(), sr)
    }
    suspend fun transcribe(cfg: AppConfig, wav: ByteArray): String? = CloudAiClient.hearAudio(cfg, wav, "audio/wav")
    private fun pcmToWav(pcm: ByteArray, sr: Int): ByteArray {
        val h = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        h.put("RIFF".toByteArray()); h.putInt(36 + pcm.size); h.put("WAVEfmt ".toByteArray())
        h.putInt(16); h.putShort(1); h.putShort(1); h.putInt(sr); h.putInt(sr * 2); h.putShort(2); h.putShort(16)
        h.put("data".toByteArray()); h.putInt(pcm.size)
        return h.array() + pcm
    }
}
