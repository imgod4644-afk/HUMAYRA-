package com.humayra.goddess.avatar

import android.content.Context
import android.view.GestureDetector
import android.opengl.Matrix
import android.view.*
import com.google.android.filament.*
import com.google.android.filament.gltfio.*
import com.google.android.filament.utils.*
import kotlinx.coroutines.flow.*
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.*

class FilamentAvatarController(private val ctx: Context) {
    companion object {
        @Volatile private var inited = false
        fun ensureInit() { if (!inited) { Utils.init(); inited = true } }
    }
    private val _status = MutableStateFlow(AvatarRenderStatus())
    val status: StateFlow<AvatarRenderStatus> = _status.asStateFlow()
    private var viewer: ModelViewer? = null
    private var sv: SurfaceView? = null
    private var motion = AvatarMotion.IDLE
    private var customPose = CustomPose("Default")
    private var joyX = 0f; private var joyZ = 0f; private var joyYaw = 0f
    private var activeCustomYaw = 0f; private var activeArm = 0f; private var activeHipY = 0f; private var activeNod = 0f
    private var startNs = System.nanoTime(); private var motionStartNs = System.nanoTime()
    private var running = false; private var keyLight = 0; private var rimLight = 0
    private val boneIds = mutableMapOf<String, Int>()
    private val baseMats = mutableMapOf<Int, FloatArray>()
    private val morphEntities = mutableListOf<Pair<Int, List<String>>>()
    private val frameCb = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!running) return
            Choreographer.getInstance().postFrameCallback(this)
            stepFrame(frameTimeNanos)
            viewer?.render(frameTimeNanos)
        }
    }
    fun attach(surface: SurfaceView, onTap: () -> Unit = {}, onHold: () -> Unit = {}) {
        if (sv === surface && viewer != null) return
        detach()
        ensureInit(); sv = surface
        val mv = ModelViewer(surface)
        mv.view.blendMode = com.google.android.filament.View.BlendMode.OPAQUE
        mv.renderer.clearOptions = mv.renderer.clearOptions.apply { clear = true; clearColor = floatArrayOf(0f, 0f, 0f, 1f) }
        setupLights(mv)
        viewer = mv
        val gd = GestureDetector(ctx, object : GestureDetector.SimpleOnGestureListener() {
            override fun onSingleTapConfirmed(e: MotionEvent): Boolean { setMotion(AvatarMotion.WAVE); onTap(); return true }
            override fun onLongPress(e: MotionEvent) { setMotion(AvatarMotion.SMILE); onHold() }
        })
        surface.setOnTouchListener { _, ev -> gd.onTouchEvent(ev); mv.onTouchEvent(ev); true }
        val lastPath = ctx.getSharedPreferences("humayra_prefs", 0).getString("active_avatar_path", "").orEmpty()
        if (lastPath.isNotBlank() && File(lastPath).exists()) loadFile(File(lastPath), AvatarSourceKind.USER_IMPORTED)
        resume()
    }
    private fun setupLights(mv: ModelViewer) {
        val eng = mv.engine; val sc = mv.scene
        sc.indirectLight = IndirectLight.Builder().irradiance(1, floatArrayOf(0.55f, 0.58f, 0.65f)).intensity(24_000f).build(eng)
        keyLight = EntityManager.get().create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL).color(1f, 0.96f, 0.92f).intensity(110_000f)
            .direction(-0.35f, -0.6f, -0.7f).castShadows(true).build(eng, keyLight)
        sc.addEntity(keyLight)
        rimLight = EntityManager.get().create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL).color(0.45f, 0.72f, 1f).intensity(55_000f)
            .direction(0.4f, -0.2f, 0.85f).build(eng, rimLight)
        sc.addEntity(rimLight)
    }
    fun loadFile(file: File, kind: AvatarSourceKind = AvatarSourceKind.USER_IMPORTED): Boolean {
        val mv = viewer ?: return false
        when (val chk = GlbValidator.validate(file)) {
            is GlbCheckResult.Invalid -> { _status.value = _status.value.copy(loaded = false, error = chk.reason); return false }
            is GlbCheckResult.Valid -> {
                val bytes = runCatching { file.readBytes() }.getOrElse { _status.value = AvatarRenderStatus(error = "Read failed: ${it.message}"); return false }
                val buf = ByteBuffer.allocateDirect(bytes.size).apply { put(bytes); rewind() }
                boneIds.clear(); baseMats.clear(); morphEntities.clear()
                if (chk.isGlb) mv.loadModelGlb(buf) else mv.loadModelGltf(buf) { uri -> loadRelative(file.parentFile, uri) }
                mv.transformToUnitCube()
                scanAsset(mv, file, kind)
                return _status.value.error == null
            }
        }
    }
    private var baseRootMat = FloatArray(16).also { Matrix.setIdentityM(it, 0) }
    private fun loadRelative(dir: File?, uri: String): ByteBuffer? {
        val f = if (dir != null) File(dir, uri) else null
        if (f == null || !f.exists()) return null
        val b = f.readBytes(); return ByteBuffer.allocateDirect(b.size).apply { put(b); rewind() }
    }
    private fun scanAsset(mv: ModelViewer, file: File, kind: AvatarSourceKind) {
        val asset = mv.asset ?: run { _status.value = AvatarRenderStatus(false, error = "Filament parse error"); return }
        val eng = mv.engine; val tm = eng.transformManager; val rm = eng.renderableManager
        tm.getInstance(asset.root).let { if (it != 0) tm.getTransform(it, baseRootMat) }
        asset.entities.forEach { e ->
            val nm = asset.getName(e)?.lowercase().orEmpty()
            if (nm.isNotEmpty()) {
                val ti = tm.getInstance(e)
                if (ti != 0) {
                    val m = FloatArray(16); tm.getTransform(ti, m); baseMats[e] = m
                    listOf("head", "neck", "spine", "chest", "hips", "leftarm", "rightarm", "upperarm_l", "upperarm_r").forEach { k -> if (nm.contains(k) && !boneIds.containsKey(k)) boneIds[k] = e }
                }
            }
            val ri = rm.getInstance(e)
            if (ri != 0 && rm.getMorphTargetCount(ri) > 0) {
                morphEntities.add(e to asset.getMorphTargetNames(e).map { it.lowercase() })
            }
        }
        val clips = asset.getInstance()?.animator?.animationCount ?: 0
        val tag = if (kind == AvatarSourceKind.TECHNICAL_SAMPLE) "Temporary Technical Rig Sample (NOT final 21+ HUMAYRA)" else file.name
        _status.value = AvatarRenderStatus(true, kind, tag, "Bones:${boneIds.size} Morphs:${morphEntities.sumOf { it.second.size }} Clips:$clips", boneIds.size, morphEntities.sumOf { it.second.size }, clips, null)
    }
    fun setMotion(m: AvatarMotion) { motion = m; motionStartNs = System.nanoTime() }
    fun setJoystick(dx: Float, dz: Float, dyaw: Float) { joyX = (joyX + dx).coerceIn(-0.9f, 0.9f); joyZ = (joyZ + dz).coerceIn(-0.9f, 0.9f); joyYaw = (joyYaw + dyaw) % 360f }
    fun resetPosition() { joyX = 0f; joyZ = 0f; joyYaw = 0f; setMotion(AvatarMotion.IDLE) }
    fun applyCustomPose(p: CustomPose) { customPose = p; joyYaw = p.yawDeg; activeNod = p.headNodDeg; activeArm = p.armRaise; activeHipY = p.hipOffsetY; setMotion(AvatarMotion.CUSTOM) }
    fun resume() { if (!running && viewer != null) { running = true; Choreographer.getInstance().postFrameCallback(frameCb) } }
    fun pause() { running = false; Choreographer.getInstance().removeFrameCallback(frameCb) }
    fun detach() {
        pause()
        viewer?.let { mv -> runCatching { mv.destroyModel() }; runCatching { if (keyLight != 0) mv.engine.destroyEntity(keyLight); if (rimLight != 0) mv.engine.destroyEntity(rimLight) } }
        keyLight = 0; rimLight = 0; viewer = null; sv = null; boneIds.clear(); baseMats.clear(); morphEntities.clear()
    }
    private fun stepFrame(ns: Long) {
        val mv = viewer ?: return; val asset = mv.asset ?: return
        val t = (ns - startNs) / 1_000_000_000f; val mt = (ns - motionStartNs) / 1_000_000_000f
        val anim = asset.getInstance()?.animator
        if (anim != null && anim.animationCount > 0) {
            val idx = pickClipIndex(anim, motion); val dur = anim.getAnimationDuration(idx).coerceAtLeast(0.1f)
            anim.applyAnimation(idx, t % dur); anim.updateBoneMatrices()
        }
        applyProceduralRig(mv, asset, t, mt); applyMorphs(mv, t)
    }
    private fun pickClipIndex(anim: Animator, m: AvatarMotion): Int {
        val keys = when (m) {
            AvatarMotion.WALK -> listOf("walk", "run"); AvatarMotion.WAVE -> listOf("wave", "hello", "jump")
            AvatarMotion.SIT -> listOf("sit"); AvatarMotion.SMILE -> listOf("dance", "thumbs", "yes")
            AvatarMotion.STRETCH -> listOf("jump", "punch", "stretch"); else -> listOf("idle", "stand", "breath")
        }
        for (k in keys) for (i in 0 until anim.animationCount) { if (anim.getAnimationName(i).lowercase().contains(k)) return i }
        return 0
    }
    private fun applyProceduralRig(mv: ModelViewer, asset: FilamentAsset, t: Float, mt: Float) {
        val tm = mv.engine.transformManager; val ri = tm.getInstance(asset.root)
        val swayX = sin(t * 1.1f) * 0.015f; val breathY = sin(t * 2.1f) * 0.012f
        val sitY = if (motion == AvatarMotion.SIT) -0.22f else if (motion == AvatarMotion.CUSTOM) activeHipY else 0f
        val walkZ = if (motion == AvatarMotion.WALK) sin(t * 4.5f) * 0.04f else 0f
        val turnDeg = if (motion == AvatarMotion.TURN) (mt * 65f) % 360f else 0f
        if (ri != 0) {
            val d = FloatArray(16); val out = FloatArray(16); Matrix.setIdentityM(d, 0)
            Matrix.translateM(d, 0, joyX + swayX, breathY + sitY, joyZ + walkZ)
            Matrix.rotateM(d, 0, joyYaw + turnDeg + sin(t * 0.7f) * 4f, 0f, 1f, 0f)
            Matrix.multiplyMM(out, 0, d, 0, baseRootMat, 0); tm.setTransform(ri, out)
        }
        (boneIds["head"] ?: boneIds["neck"])?.let { e ->
            baseMats[e]?.let { bm ->
                val out = FloatArray(16); val rot = FloatArray(16); Matrix.setIdentityM(rot, 0)
                val nod = when (motion) { AvatarMotion.LISTEN -> 8f; AvatarMotion.SPEAK -> sin(t * 5f) * 6f; AvatarMotion.CUSTOM -> activeNod; else -> sin(t * 0.9f) * 4f }
                val look = if (motion == AvatarMotion.LISTEN) 10f else sin(t * 0.65f) * 9f
                Matrix.rotateM(rot, 0, nod, 1f, 0f, 0f); Matrix.rotateM(rot, 0, look, 0f, 1f, 0f)
                Matrix.multiplyMM(out, 0, bm, 0, rot, 0); tm.setTransform(tm.getInstance(e), out)
            }
        }
    }
    private fun applyMorphs(mv: ModelViewer, t: Float) {
        if (morphEntities.isEmpty()) return
        val rm = mv.engine.renderableManager
        val blinkCycle = t % 4.2f; val blink = if (blinkCycle > 4.02f) 1f else 0f
        val talk = if (motion == AvatarMotion.SPEAK) abs(sin(t * 14f)) * 0.75f else 0f
        val smile = if (motion == AvatarMotion.SMILE || motion == AvatarMotion.WAVE) 0.7f else 0.15f
        morphEntities.forEach { (e, names) ->
            val ri = rm.getInstance(e); if (ri == 0) return@forEach
            val w = FloatArray(names.size) { i -> val n = names[i]; when { n.contains("blink") || n.contains("eye") -> blink; n.contains("mouth") || n.contains("jaw") || n.contains("viseme") || n.contains("aa") -> talk; n.contains("smile") || n.contains("happy") -> smile; else -> 0f } }
            rm.setMorphWeights(ri, w, 0)
        }
    }
}
