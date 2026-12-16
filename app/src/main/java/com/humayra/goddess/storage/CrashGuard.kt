package com.humayra.goddess.storage

import android.content.Context
import java.io.File

object CrashGuard {
    private const val PREF = "humayra_prefs"
    private const val KEY_CANARY = "avatar_load_canary"
    private const val KEY_AVATAR = "active_avatar_path"
    fun install(ctx: Context) {
        val appCtx = ctx.applicationContext
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching {
                if (isCanarySet(appCtx)) clearAvatar(appCtx)
                File(appCtx.filesDir, "last_crash.txt").writeText("${e::class.java.name}: ${e.message}\n${e.stackTraceToString().take(3500)}")
            }
            prev?.uncaughtException(t, e)
        }
    }
    fun setCanary(ctx: Context, active: Boolean) {
        ctx.getSharedPreferences(PREF, 0).edit().putBoolean(KEY_CANARY, active).commit()
    }
    fun isCanarySet(ctx: Context): Boolean = ctx.getSharedPreferences(PREF, 0).getBoolean(KEY_CANARY, false)
    fun clearAvatar(ctx: Context) {
        ctx.getSharedPreferences(PREF, 0).edit().putString(KEY_AVATAR, "").putBoolean(KEY_CANARY, false).commit()
    }
    fun setStep(ctx: Context, st: String) { ctx.getSharedPreferences(PREF, 0).edit().putString("avatar_step", st).commit() }
    fun getStep(ctx: Context) = ctx.getSharedPreferences(PREF, 0).getString("avatar_step", "").orEmpty()
    fun readAndClearCrash(ctx: Context): String? {
        val f = File(ctx.filesDir, "last_crash.txt")
        if (!f.exists()) return null
        return runCatching { f.readText() }.getOrNull().also { f.delete() }
    }
}
