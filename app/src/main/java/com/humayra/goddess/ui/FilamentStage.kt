package com.humayra.goddess.ui

import android.content.Context
import android.view.SurfaceView
import com.humayra.goddess.avatar.*
import java.io.File

class FilamentStage(ctx: Context, private val sv: SurfaceView) {
    val ctrl = FilamentAvatarController(ctx)
    fun init() { ctrl.attach(sv); ctrl.resume() }
    fun setPose(p: String) = ctrl.setMotion(when (p.lowercase()) {
        "wave" -> AvatarMotion.WAVE
        "sit" -> AvatarMotion.SIT
        "stand" -> AvatarMotion.STAND
        "smile" -> AvatarMotion.SMILE
        else -> AvatarMotion.IDLE })
    fun setSpeaking(s: Boolean) = ctrl.setMotion(if (s) AvatarMotion.SPEAK else AvatarMotion.IDLE)
    fun loadAvatar(path: String) { if (path.isNotBlank()) ctrl.loadFile(File(path)) }
    fun setTheme(bg: String, acc: String) {}
    fun setWallpaper(on: Boolean) {}
    fun onPause() = ctrl.pause()
    fun onResume() = ctrl.resume()
    fun release() = ctrl.detach()
}
