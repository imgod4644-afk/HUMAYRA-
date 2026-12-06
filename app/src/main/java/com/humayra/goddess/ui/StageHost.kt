package com.humayra.goddess.ui

import android.view.SurfaceView
import android.view.View
import android.webkit.WebView

class StageHost(ctx: android.app.Activity, web: WebView, sv: SurfaceView) {
    private val fil: FilamentStage?
    private val old: StageController?
    init {
        val useF = ctx.getSharedPreferences("humayra_prefs", 0).getBoolean("use_filament", false)
        if (useF) { web.visibility = View.GONE; sv.visibility = View.VISIBLE
            fil = FilamentStage(ctx, sv).apply { init() }; old = null
        } else { fil = null; old = StageController(ctx, web).apply { init() } }
    }
    fun setPose(p: String) { fil?.setPose(p); old?.setPose(p) }
    fun setSpeaking(s: Boolean) { fil?.setSpeaking(s); old?.setSpeaking(s) }
    fun setTheme(bg: String, acc: String) { old?.setTheme(bg, acc) }
    fun setWallpaper(on: Boolean) { old?.setWallpaper(on) }
    fun loadAvatar(p: String) { fil?.loadAvatar(p); old?.loadAvatar(p) }
    fun onPause() { fil?.onPause() }
    fun onResume() { fil?.onResume() }
    fun release() { fil?.release() }
}
