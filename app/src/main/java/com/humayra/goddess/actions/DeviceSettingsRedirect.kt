package com.humayra.goddess.actions

import android.content.*
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.humayra.goddess.service.*
import com.humayra.goddess.shizuku.ShizukuBridge
import com.humayra.goddess.storage.*
object DeviceSettingsRedirect {
    fun applyPresetOnLaunch(ctx: Context, pkg: String): String {
        val p = AppPresetStore(ctx).find(pkg)?.takeIf { it.enabled } ?: return ""
        val applied = mutableListOf<String>()
        if (p.volumePct >= 0) {
            val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.setStreamVolume(AudioManager.STREAM_MUSIC, ((p.volumePct.coerceIn(0, 100) / 100f) * am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)).toInt(), 0)
            applied.add("Vol ${p.volumePct}%")
        }
        if (p.brightnessPct > 0 && Settings.System.canWrite(ctx)) {
            Settings.System.putInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, 0)
            Settings.System.putInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS, ((p.brightnessPct.coerceIn(5, 100) / 100f) * 255).toInt())
            applied.add("Bri ${p.brightnessPct}%")
        }
        if (p.ecoMode) { AppConfig(ctx).ecoMode = true; applied.add("Eco") }
        if (p.autoOverlay && Settings.canDrawOverlays(ctx)) {
            ContextCompat.startForegroundService(ctx, Intent(ctx, FloatingOverlayService::class.java))
            applied.add("Overlay")
        }
        runCatching { HumayraAccessibilityService.applyPresetNow(ctx, p) }
        if (ShizukuBridge.hasPermission()) applied.add("Shizuku")
        return if (applied.isEmpty()) " (Preset: ${p.label})" else " [Preset: ${applied.joinToString(", ")}]"
    }
    fun openExactSetting(ctx: Context, rawKey: String): String {
        val k = rawKey.trim().lowercase(); val pkgUri = Uri.parse("package:${ctx.packageName}")
        val intents: List<Intent> = when (k) {
            "wifi" -> listOfNotNull(if (Build.VERSION.SDK_INT >= 29) Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY) else null, Intent(Settings.ACTION_WIFI_SETTINGS))
            "mobile_data", "data", "cellular" -> listOf(Intent(Settings.ACTION_DATA_ROAMING_SETTINGS), Intent(Settings.ACTION_WIRELESS_SETTINGS))
            "bluetooth", "bt" -> listOf(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
            "hotspot" -> listOf(Intent("android.settings.TETHER_SETTINGS"), Intent(Settings.ACTION_WIRELESS_SETTINGS))
            "airplane" -> listOf(Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS))
            "dark_mode", "dark", "brightness", "auto_rotate", "rotate", "timeout", "display" -> listOf(Intent(Settings.ACTION_DISPLAY_SETTINGS))
            "dnd", "sound" -> listOf(Intent(Settings.ACTION_SOUND_SETTINGS), Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            "battery_saver", "battery" -> listOf(Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS), Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            "location", "gps" -> listOf(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            "overlay" -> listOf(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, pkgUri))
            "write_settings" -> listOf(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, pkgUri))
            "accessibility" -> listOf(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            "notifications", "notif_access" -> listOf(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            "usage" -> listOf(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            "tts" -> listOf(Intent("com.android.settings.TTS_SETTINGS"))
            "autostart" -> listOf(Intent().setComponent(ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")))
            else -> listOf(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri))
        }
        for (i in intents) { if (runCatching { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return "↪️ Opened $k settings" }
        ctx.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return "↪️ Opened Android Settings"
    }
    suspend fun control(ctx: Context, s: String, v: String): String {
        val k = s.trim().lowercase(); val on = !v.equals("off", true) && !v.equals("false", true) && v != "0"
        val sh = ShizukuBridge.hasPermission()
        if (k == "volume") {
            val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val pct = (v.toIntOrNull() ?: 60).coerceIn(0, 100)
            am.setStreamVolume(AudioManager.STREAM_MUSIC, ((pct / 100f) * am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)).toInt(), 0)
            return "✅ Volume $pct%"
        }
        if (sh) when (k) {
            "mobile_data", "data", "cellular" -> return ShizukuBridge.setData(ctx, on).fold({ "✅ Data $v" }, { openExactSetting(ctx, "mobile_data") })
            "wifi" -> return ShizukuBridge.setWifi(ctx, on).fold({ "✅ Wi-Fi $v" }, { openExactSetting(ctx, "wifi") })
            "bluetooth", "bt" -> return ShizukuBridge.setBluetooth(ctx, on).fold({ "✅ BT $v" }, { openExactSetting(ctx, "bluetooth") })
            "dark_mode", "dark" -> return ShizukuBridge.setDarkMode(ctx, on).fold({ "✅ Dark $v" }, { openExactSetting(ctx, "dark_mode") })
            "dnd" -> return ShizukuBridge.setDnd(ctx, on).fold({ "✅ DND $v" }, { openExactSetting(ctx, "dnd") })
            "auto_rotate", "rotate" -> return ShizukuBridge.setAutoRotate(ctx, on).fold({ "✅ Rotate $v" }, { openExactSetting(ctx, "auto_rotate") })
            "battery_saver" -> return ShizukuBridge.setBatterySaver(ctx, on).fold({ "✅ Battery $v" }, { openExactSetting(ctx, "battery_saver") })
            "airplane" -> return ShizukuBridge.setAirplane(ctx, on).fold({ "✅ Airplane $v" }, { openExactSetting(ctx, "airplane") })
            "brightness" -> { ShizukuBridge.setBrightness(ctx, v.toIntOrNull() ?: 60); return "✅ Brightness $v%" }
            "timeout" -> { ShizukuBridge.setScreenTimeoutSec(ctx, v.toIntOrNull() ?: 60); return "✅ Timeout ${v}s" }
            "force_stop" -> { val p = FuzzyMatch.bestPackage(ctx, v) ?: v; ShizukuBridge.forceStop(ctx, p); return "✅ Stopped $p" }
        }
        if (k == "brightness" && Settings.System.canWrite(ctx)) {
            val pct = (v.toIntOrNull() ?: 60).coerceIn(5, 100)
            Settings.System.putInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, 0)
            Settings.System.putInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS, ((pct / 100f) * 255).toInt())
            return "✅ Brightness $pct%"
        }
        if ((k == "auto_rotate" || k == "rotate") && Settings.System.canWrite(ctx)) {
            Settings.System.putInt(ctx.contentResolver, Settings.System.ACCELEROMETER_ROTATION, if (on) 1 else 0)
            return "✅ Auto-Rotate ${if (on) "ON" else "OFF"}"
        }
        return openExactSetting(ctx, k)
    }
}
