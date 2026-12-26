package com.humayra.goddess.core

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import android.provider.Settings

object DeviceTools {

    fun torch(ctx: Context, on: Boolean): String {
        return runCatching {
            val cm = ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val id = cm.cameraIdList.firstOrNull {
                cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            if (id == null) {
                "❌ ফ্ল্যাশ নেই"
            } else {
                cm.setTorchMode(id, on)
                if (on) "🔆 টর্চ জ্বালালাম" else "🌑 টর্চ নেভালাম"
            }
        }.getOrElse { "❌ টর্চ: ${it.message}" }
    }

    fun volume(ctx: Context, pct: Int): String {
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val p = pct.coerceIn(0, 100)
        am.setStreamVolume(AudioManager.STREAM_MUSIC, p * max / 100, 0)
        return "🔊 ভলিউম $p%"
    }

    fun volumeDelta(ctx: Context, d: Int): String {
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / max
        return volume(ctx, (cur + d).coerceIn(0, 100))
    }

    fun brightness(ctx: Context, pct: Int): String {
        val p = pct.coerceIn(5, 100)
        if (ctx is Activity) {
            ctx.window.attributes = ctx.window.attributes.apply { screenBrightness = p / 100f }
            return "☀️ উজ্জ্বলতা $p%"
        }
        if (Settings.System.canWrite(ctx)) {
            Settings.System.putInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS, p * 255 / 100)
            return "☀️ উজ্জ্বলতা $p%"
        }
        return "⚠️ WRITE_SETTINGS নেই"
    }

    fun battery(ctx: Context): String {
        val bm = ctx.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val p = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        val i = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val t = (i?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
        return "🔋 $p% • 🌡 $t°C"
    }

    fun storage(): String {
        val s = StatFs(Environment.getDataDirectory().path)
        return "💾 খালি ${s.availableBytes / 1073741824L}GB / ${s.totalBytes / 1073741824L}GB"
    }

    fun openApp(ctx: Context, name: String): String {
        val pm = ctx.packageManager
        val q = name.lowercase().trim()
        val hits = pm.getInstalledApplications(0)
            .filter { pm.getApplicationLabel(it).toString().lowercase().contains(q) }
        if (hits.isEmpty()) return "❌ '$name' নামে অ্যাপ নেই"
        val best = hits.minByOrNull { pm.getApplicationLabel(it).toString().length }!!
        val i = pm.getLaunchIntentForPackage(best.packageName) ?: return "❌ খোলা যায় না"
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(i)
        return "📱 ${pm.getApplicationLabel(best)} খুললাম"
    }
}
