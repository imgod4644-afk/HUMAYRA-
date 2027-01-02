package com.humayra.goddess.core

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import android.provider.Settings

object DeviceTools {

    private var cache: List<Triple<String, String, String>>? = null

    private val appAlias = mapOf(
        "ইউটিউব" to "youtube", "টেলিগ্রাম" to "telegram", "হোয়াটসঅ্যাপ" to "whatsapp",
        "ফেসবুক" to "facebook", "ইনস্টাগ্রাম" to "instagram", "ক্রোম" to "chrome",
        "জিমেইল" to "gmail", "ক্যামেরা" to "camera", "গ্যালারি" to "gallery",
        "সেটিংস" to "settings", "মেসেজ" to "messages", "ফোন" to "phone",
        "ক্যালকুলেটর" to "calculator", "ম্যাপস" to "maps", "স্পটিফাই" to "spotify",
        "প্লে স্টোর" to "playstore", "নোট" to "notes", "ক্লক" to "clock"
    )

    private val searchRx = Regex("(?i)(সার্চ|search|খুঁজে|খোঁজো|দেখাও)")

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

    private fun normName(s: String): String {
        var x = s.lowercase().trim()
        appAlias.forEach { (k, v) -> if (x.contains(k)) x = x.replace(k, v) }
        return BengaliRomanizer.fold(x)
    }

    private fun dist(a: String, b: String): Int {
        val dp = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = dp[0]
            dp[0] = i
            for (j in 1..b.length) {
                val tmp = dp[j]
                dp[j] = minOf(dp[j] + 1, dp[j - 1] + 1, prev + if (a[i - 1] == b[j - 1]) 0 else 1)
                prev = tmp
            }
        }
        return dp[b.length]
    }

    private fun index(ctx: Context): List<Triple<String, String, String>> {
        cache?.let { if (it.isNotEmpty()) return it }
        val pm = ctx.packageManager
        val out = ArrayList<Triple<String, String, String>>()
        runCatching {
            pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                .forEach { ri ->
                    val raw = ri.loadLabel(pm).toString()
                    out.add(Triple(normName(raw), raw.lowercase().trim(), ri.activityInfo.packageName))
                }
        }
        cache = out
        return out
    }

    fun openApp(ctx: Context, name: String): String {
        val q = name.trim()
        if (q.isBlank()) return "❌ কোন অ্যাপ?"
        val hits = AppResolve.resolve(ctx, q)
        if (hits.isEmpty()) return "❌ '" + q + "' পাইনি"
        val top = hits.first()
        if (hits.size >= 2 && top.score - hits[1].score <= 10) {
            AppResolve.remember(hits)
            return "🤔 কোনটা? " + hits.mapIndexed { i, h -> (i + 1).toString() + ". " + h.label }.joinToString("  ")
        }
        val li = ctx.packageManager.getLaunchIntentForPackage(top.pkg) ?: return "❌ " + top.label + " খোলা যায় না"
        li.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); ctx.startActivity(li)
        AppResolve.bump(ctx, top.pkg)
        return "✅ " + top.label
    }
}
