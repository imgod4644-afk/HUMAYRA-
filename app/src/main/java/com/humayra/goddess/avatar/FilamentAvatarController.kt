package com.humayra.goddess.avatar

import android.app.ActivityManager
import android.content.Context
import android.opengl.Matrix
import android.view.*
import android.view.GestureDetector
import com.google.android.filament.*
import com.google.android.filament.gltfio.*
import com.google.android.filament.utils.*
import com.humayra.goddess.ai.LocalLlamaEngine
import com.humayra.goddess.storage.CrashGuard
import kotlinx.coroutines.flow.*
import java.io.*
import java.nio.ByteBuffer
import kotlin.math.*
class FilamentAvatarController(private val ctx: Context) {
    companion object {
        @Volatile private var inited = false
        fun ensureInit() { if (!inited) { Utils.init(); inited = true } }
    }
    private val _status = MutableStateFlow(AvatarRenderStatus())
    val status: StateFlow<AvatarRenderStatus> = _status.asStateFlow()
    private var viewer: ModelViewer? = null; private var sv: SurfaceView? = null
    private var motion = AvatarMotion.IDLE; private var customPose = CustomPose("Default")
    private var joyX = 0f; private var joyZ = 0f; private var joyYaw = 0f
    private var activeArm = 0f; private var activeHipY = 0f; private var activeNod = 0f
    private var startNs = System.nanoTime(); private var motionStartNs = System.nanoTime()
    private var running = false; private var keyLight = 0; private var rimLight = 0; private var okFrames = 0
    private val boneIds = mutableMapOf<String, Int>(); private val baseMats = mutableMapOf<Int, FloatArray>()
    private val morphEntities = mutableListOf<Triple<Int, Int, List<String>>>()
    private var baseRootMat = FloatArray(16).also { Matrix.setIdentityM(it, 0) }
    private val frameCb = object : Choreographer.FrameCallback {
        override fun doFrame(ns: Long) {
            if (!running) return
            Choreographer.getInstance().postFrameCallback(this)
            try {
                stepFrame(ns); viewer?.render(ns)
                if (okFrames < 3 && viewer?.asset != null) { okFrames++; if (okFrames >= 3) { CrashGuard.setCanary(ctx, false); CrashGuard.setStep(ctx, "OK") } }
            } catch (t: Throwable) {
                pause(); CrashGuard.clearAvatar(ctx)
                _status.value = AvatarRenderStatus(false, error = "3D Render Error: ${t.message}")
            }
        }
    }
    fun setVisible(v: Boolean) { sv?.post { sv?.visibility = if (v) android.view.View.VISIBLE else android.view.View.GONE } }
    fun attach(surface: SurfaceView, onTap: () -> Unit = {}, onHold: () -> Unit = {}) {
        if (sv === surface && viewer != null) return
        detach(); ensureInit(); sv = surface
        surface.visibility = android.view.View.GONE
        val mv = ModelViewer(surface)
        mv.view.blendMode = com.google.android.filament.View.BlendMode.OPAQUE
        mv.renderer.clearOptions = mv.renderer.clearOptions.apply { clear = true; clearColor = floatArrayOf(0.024f, 0.031f, 0.09f, 1f) }
        setupLights(mv); viewer = mv
        val gd = GestureDetector(ctx, object : GestureDetector.SimpleOnGestureListener() {
            override fun onSingleTapConfirmed(e: MotionEvent): Boolean { setMotion(AvatarMotion.WAVE); onTap(); return true }
            override fun onLongPress(e: MotionEvent) { setMotion(AvatarMotion.SMILE); onHold() }
        })
        surface.setOnTouchListener { _, ev -> gd.onTouchEvent(ev); mv.onTouchEvent(ev); true }
        if (CrashGuard.isCanarySet(ctx)) {
            val stp = CrashGuard.getStep(ctx); CrashGuard.clearAvatar(ctx)
            _status.value = AvatarRenderStatus(false, error = "3D crashed at [$stp] & skipped. Try lighter .glb/.vrm.")
        } else {
            val last = ctx.getSharedPreferences("humayra_prefs", 0).getString("active_avatar_path", "").orEmpty()
            if (last.isNotBlank() && File(last).exists()) {
                val k = if (last.contains("Sample", true) || last.contains("RobotExpressive", true)) AvatarSourceKind.TECHNICAL_SAMPLE else AvatarSourceKind.USER_IMPORTED
                loadFile(File(last), k)
            }
        }
        resume()
    }
    private fun setupLights(mv: ModelViewer) {
        val eng = mv.engine; val sc = mv.scene
        sc.indirectLight = IndirectLight.Builder().irradiance(1, floatArrayOf(0.55f, 0.58f, 0.65f)).intensity(24_000f).build(eng)
        keyLight = EntityManager.get().create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL).color(1f, 0.96f, 0.92f).intensity(110_000f).direction(-0.35f, -0.6f, -0.7f).castShadows(true).build(eng, keyLight)
        sc.addEntity(keyLight)
        rimLight = EntityManager.get().create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL).color(0.45f, 0.72f, 1f).intensity(55_000f).direction(0.4f, -0.2f, 0.85f).build(eng, rimLight)
        sc.addEntity(rimLight)
    }
    fun loadFile(file: File, kind: AvatarSourceKind = AvatarSourceKind.USER_IMPORTED): Boolean {
        val mv = viewer ?: return false
        _status.value = _status.value.copy(detail = "Optimizing 3D textures...", error = null)
        val opt = GlbTextureOptimizer.prepare(ctx, file)
        val ready = when (opt) {
            is GlbOptResult.Rejected -> { _status.value = AvatarRenderStatus(false, error = opt.reason); return false }
            is GlbOptResult.Ready -> opt.file
        }
        val len = ready.length()
        val mi = ActivityManager.MemoryInfo().also { (ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(it) }
        if (mi.availMem < 300L * 1024 * 1024) { _status.value = AvatarRenderStatus(false, error = "Low free RAM (<300MB) for 3D"); return false }
        if (len > 4L * 1024 * 1024) { LocalLlamaEngine.releaseAll(); System.gc() }
        val isGlb = ready.extension.equals("glb", true) || ready.extension.equals("vrm", true)
        return try {
            val buf = FileInputStream(ready).channel.use { ch -> val b = ByteBuffer.allocateDirect(len.toInt()); while (b.hasRemaining()) if (ch.read(b) < 0) break; b.flip(); b }
            boneIds.clear(); baseMats.clear(); morphEntities.clear(); okFrames = 0
            CrashGuard.setCanary(ctx, true); CrashGuard.setStep(ctx, "DESTROY_OLD"); runCatching { mv.destroyModel() }
            CrashGuard.setStep(ctx, "LOAD_GLB")
            if (isGlb) mv.loadModelGlb(buf) else mv.loadModelGltf(buf) { uri -> loadRelative(file.parentFile, uri) }
            if (mv.asset == null) { CrashGuard.clearAvatar(ctx); _status.value = AvatarRenderStatus(false, error = "Unsupported 3D/VRM asset"); return false }
            CrashGuard.setStep(ctx, "UNIT_CUBE"); mv.transformToUnitCube()
            CrashGuard.setStep(ctx, "SCAN_ASSET"); scanAsset(mv, file, kind)
            CrashGuard.setStep(ctx, "FIRST_FRAME"); setVisible(true); resume(); _status.value.error == null
        } catch (t: Throwable) {
            CrashGuard.clearAvatar(ctx); setVisible(false); runCatching { mv.destroyModel() }
            _status.value = AvatarRenderStatus(false, error = "3D Load Failed: ${t.message}"); false
        }
    }
    private fun loadRelative(dir: File?, uri: String): ByteBuffer? {
        val f = if (dir != null) File(dir, uri) else null; if (f == null || !f.exists()) return null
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
                    listOf("head", "neck", "spine", "chest", "hips").forEach { k -> if (nm.contains(k) && !boneIds.containsKey(k)) boneIds[k] = e }
                    val isL = nm.contains("_l") || nm.contains("left") || nm.contains("l_")
                    val isR = nm.contains("_r") || nm.contains("right") || nm.contains("r_")
                    if (nm.contains("upperarm") || nm.contains("upper_arm") || nm.contains("leftarm") || nm.contains("rightarm")) { if (isL) boneIds.putIfAbsent("arm_l", e) else if (isR) boneIds.putIfAbsent("arm_r", e) }
                    if (nm.contains("upperleg") || nm.contains("upper_leg") || nm.contains("thigh")) { if (isL) boneIds.putIfAbsent("leg_l", e) else if (isR) boneIds.putIfAbsent("leg_r", e) }
                }
            }
            val ri = rm.getInstance(e); val mc = if (ri != 0) rm.getMorphTargetCount(ri) else 0
            if (mc > 0) {
                val raw = runCatching { asset.getMorphTargetNames(e) }.getOrNull().orEmpty()
                morphEntities.add(Triple(e, mc, List(mc) { i -> raw.getOrNull(i)?.lowercase().orEmpty() }))
            }
        }
        val clips = asset.getInstance()?.animator?.animationCount ?: 0
        val tag = if (kind == AvatarSourceKind.TECHNICAL_SAMPLE) "Temporary Technical Rig Sample (NOT final 21+ HUMAYRA)" else file.name
        val mSum = morphEntities.sumOf { it.second }
        _status.value = AvatarRenderStatus(true, kind, tag, "Bones:${boneIds.size} Morphs:$mSum Clips:$clips", boneIds.size, mSum, clips, null)
    }
    fun setMotion(m: AvatarMotion) { motion = m; motionStartNs = System.nanoTime() }
    fun setJoystick(dx: Float, dz: Float, dyaw: Float) { joyX = (joyX + dx).coerceIn(-0.9f, 0.9f); joyZ = (joyZ + dz).coerceIn(-0.9f, 0.9f); joyYaw = (joyYaw + dyaw) % 360f }
    fun resetPosition() { joyX = 0f; joyZ = 0f; joyYaw = 0f; activeArm = 0f; activeHipY = 0f; activeNod = 0f; setMotion(AvatarMotion.IDLE) }
    fun capturePose(name: String) = CustomPose(name, joyYaw, 0f, activeNod, activeArm, activeHipY, 1f)
    fun applyCustomPose(p: CustomPose) { customPose = p; joyYaw = p.yawDeg; activeNod = p.headNodDeg; activeArm = p.armRaise; activeHipY = p.hipOffsetY; setMotion(AvatarMotion.CUSTOM) }
    fun resume() { if (!running && viewer != null) { running = true; Choreographer.getInstance().postFrameCallback(frameCb) } }
    fun pause() { running = false; Choreographer.getInstance().removeFrameCallback(frameCb) }
    fun detach() { pause(); keyLight = 0; rimLight = 0; viewer = null; sv = null; boneIds.clear(); baseMats.clear(); morphEntities.clear() }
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
        for (k in keys) for (i in 0 until anim.animationCount) { if (anim.getAnimationName(i).orEmpty().lowercase().contains(k)) return i }
        return 0
    }
    private fun rotBone(tm: TransformManager, key: String, ax: Float, ay: Float, az: Float) {
        boneIds[key]?.let { e -> baseMats[e]?.let { bm ->
            val ti = tm.getInstance(e); if (ti == 0) return@let
            val r = FloatArray(16); val o = FloatArray(16); Matrix.setIdentityM(r, 0)
            if (ax != 0f) Matrix.rotateM(r, 0, ax, 1f, 0f, 0f); if (ay != 0f) Matrix.rotateM(r, 0, ay, 0f, 1f, 0f); if (az != 0f) Matrix.rotateM(r, 0, az, 0f, 0f, 1f)
            Matrix.multiplyMM(o, 0, bm, 0, r, 0); tm.setTransform(ti, o)
        } }
    }
    private fun rotBone(tm: TransformManager, key: String, ax: Float, ay: Float, az: Float) {
        boneIds[key]?.let { e -> baseMats[e]?.let { bm ->
            val ti = tm.getInstance(e); if (ti == 0) return@let
            val r = FloatArray(16); val o = FloatArray(16); Matrix.setIdentityM(r, 0)
            if (ax != 0f) Matrix.rotateM(r, 0, ax, 1f, 0f, 0f); if (ay != 0f) Matrix.rotateM(r, 0, ay, 0f, 1f, 0f); if (az != 0f) Matrix.rotateM(r, 0, az, 0f, 0f, 1f)
            Matrix.multiplyMM(o, 0, bm, 0, r, 0); tm.setTransform(ti, o)
        } }
    }
    private fun applyProceduralRig(mv: ModelViewer, asset: FilamentAsset, t: Float, mt: Float) {
        val tm = mv.engine.transformManager; val ri = tm.getInstance(asset.root)
        val sitY = if (motion == AvatarMotion.SIT) -0.22f else if (motion == AvatarMotion.CUSTOM) activeHipY else 0f
        val walkBob = if (motion == AvatarMotion.WALK) abs(sin(t * 9f)) * 0.025f else sin(t * 2.1f) * 0.012f
        val walkZ = if (motion == AvatarMotion.WALK) sin(t * 4.5f) * 0.05f else 0f
        val turnDeg = if (motion == AvatarMotion.TURN) (mt * 75f) % 360f else 0f
        if (ri != 0) {
            val d = FloatArray(16); val out = FloatArray(16); Matrix.setIdentityM(d, 0)
            Matrix.translateM(d, 0, joyX + sin(t * 1.1f) * 0.015f, walkBob + sitY, joyZ + walkZ)
            Matrix.rotateM(d, 0, joyYaw + turnDeg + sin(t * 0.7f) * 4f, 0f, 1f, 0f)
            Matrix.multiplyMM(out, 0, d, 0, baseRootMat, 0); tm.setTransform(ri, out)
        }
        val nod = when (motion) { AvatarMotion.LISTEN -> 8f; AvatarMotion.SPEAK -> sin(t * 5f) * 6f; AvatarMotion.STRETCH -> -12f; AvatarMotion.CUSTOM -> activeNod; else -> sin(t * 0.9f) * 4f }
        val look = if (motion == AvatarMotion.LISTEN) 10f else sin(t * 0.65f) * 9f
        rotBone(tm, "head", nod, look, 0f); if (!boneIds.containsKey("head")) rotBone(tm, "neck", nod, look, 0f)
        val lZ = when (motion) { AvatarMotion.WAVE -> 122f + sin(t * 6f) * 26f; AvatarMotion.STRETCH -> 150f; AvatarMotion.SIT -> -48f; AvatarMotion.CUSTOM -> -64f + activeArm; else -> -64f + sin(t * 2f) * 2f }
        val rZ = when (motion) { AvatarMotion.STRETCH -> -150f; AvatarMotion.SIT -> 48f; AvatarMotion.CUSTOM -> 64f - activeArm; else -> 64f - sin(t * 2f) * 2f }
        val sw = if (motion == AvatarMotion.WALK) sin(t * 4.5f) * 26f else 0f
        rotBone(tm, "arm_l", sw, 0f, lZ); rotBone(tm, "arm_r", -sw, 0f, rZ)
        val legX = if (motion == AvatarMotion.SIT) -75f else sw * 1.1f
        rotBone(tm, "leg_l", -legX, 0f, 0f); rotBone(tm, "leg_r", legX, 0f, 0f)
    }
    private fun applyMorphs(mv: ModelViewer, t: Float) {
        if (morphEntities.isEmpty()) return
        val rm = mv.engine.renderableManager; val blink = if ((t % 4.2f) > 4.02f) 1f else 0f
        val talk = if (motion == AvatarMotion.SPEAK) abs(sin(t * 14f)) * 0.78f else 0f
        val smile = if (motion == AvatarMotion.SMILE || motion == AvatarMotion.WAVE) 0.75f else 0.12f
        morphEntities.forEach { (e, mc, names) ->
            val ri = rm.getInstance(e); if (ri == 0 || rm.getMorphTargetCount(ri) != mc) return@forEach
            val w = FloatArray(mc) { i -> val n = names.getOrElse(i) { "" }; when {
                n.contains("blink") || n.contains("eye_close") -> blink
                n == "a" || n == "o" || n.endsWith("_a") || n.contains("mth_a") || n.contains("mouth") || n.contains("jaw") || n.contains("viseme") || n.contains("aa") -> talk
                n.contains("smile") || n.contains("happy") || n.contains("joy") || n.contains("fun") -> smile
                else -> 0f
            } }
            rm.setMorphWeights(ri, w, 0)
        }
    }
}
