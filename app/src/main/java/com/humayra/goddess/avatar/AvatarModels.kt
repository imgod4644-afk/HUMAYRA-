package com.humayra.goddess.avatar

import android.content.Context
import org.json.*
import java.io.File

enum class AvatarMotion { IDLE, LISTEN, SPEAK, WAVE, SIT, STAND, WALK, TURN, SMILE, STRETCH, CUSTOM }
enum class AvatarSourceKind { NONE, TECHNICAL_SAMPLE, USER_IMPORTED }

data class CustomPose(
    val name: String,
    val yawDeg: Float = 0f,
    val pitchDeg: Float = 0f,
    val headNodDeg: Float = 0f,
    val armRaise: Float = 0f,
    val hipOffsetY: Float = 0f,
    val zoom: Float = 1f
)

data class AvatarRenderStatus(
    val loaded: Boolean = false,
    val sourceKind: AvatarSourceKind = AvatarSourceKind.NONE,
    val label: String = "No avatar loaded",
    val detail: String = "Import a valid .glb / .gltf or load technical test sample",
    val boneCount: Int = 0,
    val morphCount: Int = 0,
    val clipCount: Int = 0,
    val error: String? = null, val useWebVrm: Boolean = false, val path: String = ""
)

sealed class GlbCheckResult {
    data class Valid(val isGlb: Boolean, val sizeBytes: Long) : GlbCheckResult()
    data class Invalid(val reason: String) : GlbCheckResult()
}

object GlbValidator {
    fun validate(file: File): GlbCheckResult {
        if (!file.exists()) return GlbCheckResult.Invalid("File not found: ${file.name}")
        val len = file.length()
        if (len < 64L) return GlbCheckResult.Invalid("File too small/corrupt (${len}B)")
        if (len > 180L * 1024 * 1024) return GlbCheckResult.Invalid("File >180MB (unsafe for 6GB RAM)")
        val head = ByteArray(12)
        runCatching { file.inputStream().use { it.read(head) } }.onFailure { return GlbCheckResult.Invalid("Read error: ${it.message}") }
        val isGlb = head[0] == 'g'.code.toByte() && head[1] == 'l'.code.toByte() && head[2] == 'T'.code.toByte() && head[3] == 'F'.code.toByte()
        if (isGlb) return GlbCheckResult.Valid(true, len)
        val txt = runCatching { file.bufferedReader().use { r -> CharArray(256).let { c -> val n = r.read(c); if (n > 0) String(c, 0, n) else "" } } }.getOrDefault("")
        if (txt.trimStart().startsWith("{") && txt.contains("asset")) return GlbCheckResult.Valid(false, len)
        return GlbCheckResult.Invalid("Unsupported/invalid 3D asset (needs .glb, .gltf, or glTF-based .vrm)")
    }
}

class MotionPresetStore(ctx: Context) {
    private val file = File(ctx.filesDir, "godgod_poses.json")
    fun list(): List<CustomPose> {
        if (!file.exists()) return emptyList()
        val arr = runCatching { JSONArray(file.readText()) }.getOrNull() ?: return emptyList()
        return (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }.map { o ->
            CustomPose(o.optString("n"), o.optDouble("y", 0.0).toFloat(), o.optDouble("p", 0.0).toFloat(),
                o.optDouble("h", 0.0).toFloat(), o.optDouble("a", 0.0).toFloat(), o.optDouble("hy", 0.0).toFloat(), o.optDouble("z", 1.0).toFloat())
        }
    }
    fun save(p: CustomPose) {
        val all = list().filterNot { it.name.equals(p.name, true) } + p
        val arr = JSONArray().apply {
            all.forEach { x ->
                put(JSONObject().put("n", x.name).put("y", x.yawDeg).put("p", x.pitchDeg).put("h", x.headNodDeg).put("a", x.armRaise).put("hy", x.hipOffsetY).put("z", x.zoom))
            }
        }
        file.writeText(arr.toString())
    }
    fun delete(name: String) {
        val arr = JSONArray()
        list().filterNot { it.name.equals(name, true) }.forEach { x ->
            arr.put(JSONObject().put("n", x.name).put("y", x.yawDeg).put("p", x.pitchDeg).put("h", x.headNodDeg).put("a", x.armRaise).put("hy", x.hipOffsetY).put("z", x.zoom))
        }
        file.writeText(arr.toString())
    }
}
