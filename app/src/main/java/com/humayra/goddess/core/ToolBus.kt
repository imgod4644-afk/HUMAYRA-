package com.humayra.goddess.core

import android.app.ActivityManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.humayra.goddess.actions.ReminderWorker
import com.humayra.goddess.service.HumayraAccessibilityService
import com.humayra.goddess.shizuku.ShizukuBridge
import com.humayra.goddess.storage.AppConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit

data class ToolCall(val name: String, val args: Map<String, String>, val risk: Risk)

object ToolBus {
    private var log: AuditLog? = null

    suspend fun run(ctx: Context, plan: List<ToolCall>, cfg: AppConfig): List<String> =
        withContext(Dispatchers.Default) {
            plan.map { c ->
                async {
                    if (c.risk.needsConfirm) return@async "⚠️ " + c.name + ": কনফার্ম দরকার"
                    val (r, ms) = Latency.time { exec(ctx, c) }
                    runCatching {
                        (log ?: AuditLog(ctx).also { log = it }).write(c.name, c.args.toString(), c.risk, true, r)
                    }
                    r + " (" + ms + "ms)"
                }
            }.awaitAll()
        }

    private fun notesFile(ctx: Context) = File(ctx.filesDir, "notes.txt")

    private suspend fun exec(ctx: Context, c: ToolCall): String = runCatching {
        when (c.name) {
            "torch" -> DeviceTools.torch(ctx, c.args["on"] == "1")
            "volume" -> c.args["pct"]?.let { DeviceTools.volume(ctx, it.toInt()) } ?: DeviceTools.volumeDelta(ctx, c.args["delta"]?.toInt() ?: 15)
            "brightness" -> c.args["pct"]?.let { DeviceTools.brightness(ctx, it.toInt()) } ?: DeviceTools.brightness(ctx, 60)
            "battery" -> DeviceTools.battery(ctx)
            "storage" -> DeviceTools.storage()
            "open_app" -> DeviceTools.openApp(ctx, c.args["name"].orEmpty())
            "image" -> MediaTools.image(ctx, c.args["prompt"].orEmpty())

            "type_visible" -> Input.visible(ctx, c.args["text"].orEmpty())
            "type_paste" -> Input.paste(ctx, c.args["text"].orEmpty())
            "sh" -> if (Bridge.alive()) Bridge.post("/sh", "{\"cmd\":\"" + (c.args["cmd"].orEmpty().replace("\"", "\\\"")) + "\"}")
                    else if (ShizukuBridge.hasPermission()) ShizukuBridge.runShell(ctx, c.args["cmd"].orEmpty()).getOrElse { it.message ?: "err" }
                    else "⚠️ শেলের জন্য Shizuku বা Termux ব্রিজ দরকার"
            "app_index" -> AppIndex.stats(ctx)
            "force_stop" -> {
                val q = c.args["name"].orEmpty()
                val hit = AppIndex.find(ctx, q).firstOrNull() ?: return "❌ '" + q + "' নেই"
                if (!ShizukuBridge.hasPermission()) return "⚠️ জোর বন্ধে Shizuku দরকার"
                ShizukuBridge.forceStop(ctx, hit.pkg)
                "🛑 " + hit.label + " বন্ধ"
            }
            "selfcheck" -> {
                val r = mutableListOf<String>()
                fun t(n: String, ok: Boolean) { r.add((if (ok) "✅ " else "❌ ") + n) }
                t("বাংলা সংখ্যা", BengaliNum.parse("পঞ্চাশ") == 50)
                t("গ্রামার টর্চ off", Grammar.parse("torch off").firstOrNull()?.slots?.get("on") == "0")
                t("রাউটার", Router.route("ব্যাটারি কত")?.calls?.firstOrNull()?.name == "battery")
                t("মাস্কিং", Redactor.clean("AIzaSyABCDEFGHIJKLMNOPQRSTUV").contains("«key»"))
                t("ব্যাটারি পড়া", DeviceTools.battery(ctx).contains("%"))
                t("টর্চ", DeviceTools.torch(ctx, true).contains("টর্চ"))
                val bad = r.count { it.startsWith("❌") }
                (if (bad == 0) "সব ঠিক — ${r.size} টা" else "$bad টা ভাঙা") + "\n" + r.joinToString("\n")
            }
            "ram" -> {
                val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
                val mi = ActivityManager.MemoryInfo()
                am.getMemoryInfo(mi)
                "🧠 খালি ${mi.availMem / 1048576}MB / ${mi.totalMem / 1048576}MB"
            }
            "temp" -> DeviceTools.battery(ctx).substringAfter("•", "")
            "network" -> {
                val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
                val n = cm.activeNetwork
                val cap = n?.let { cm.getNetworkCapabilities(it) }
                when {
                    cap == null -> "📴 নেট নেই"
                    cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "📶 Wi-Fi চালু"
                    cap.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "📶 মোবাইল ডেটা চালু"
                    else -> "📶 নেট আছে"
                }
            }

            "note_add" -> {
                val t = c.args["text"].orEmpty().trim()
                if (t.isBlank()) "❌ নোটে কী লিখব?" else {
                    notesFile(ctx).appendText("${System.currentTimeMillis()}\t$t\n")
                    "📝 নোটে লিখেছি"
                }
            }
            "note_read" -> {
                val f = notesFile(ctx)
                if (!f.exists()) "📝 কোনো নোট নেই"
                else f.readLines().takeLast(5).joinToString("\n") { it.substringAfter("\t") }
            }

            "clip_read" -> {
                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val s = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()
                if (s.isNullOrBlank()) "📋 ক্লিপবোর্ড খালি" else "📋 $s"
            }
            "clip_write" -> {
                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("humayra", c.args["text"].orEmpty()))
                "📋 কপি করেছি"
            }

            "file_list" -> {
                val d = File(ctx.filesDir, "workspace").apply { mkdirs() }
                val l = d.listFiles()?.take(30)?.joinToString("\n") { it.name }.orEmpty()
                if (l.isBlank()) "📁 ওয়ার্কস্পেস খালি" else l
            }
            "file_find" -> {
                val q = c.args["query"].orEmpty().lowercase()
                val hits = File(ctx.filesDir, "workspace").walkTopDown().filter { it.isFile && it.name.lowercase().contains(q) }.take(15).map { it.name }.toList()
                if (hits.isEmpty()) "📁 '$q' পাওয়া যায়নি" else hits.joinToString("\n")
            }

            "remind_in" -> {
                val m = c.args["minutes"]?.toIntOrNull()?.coerceIn(1, 1440) ?: 10
                val what = c.args["what"].orEmpty().ifBlank { "মনে করানো" }
                WorkManager.getInstance(ctx).enqueue(
                    OneTimeWorkRequestBuilder<ReminderWorker>()
                        .setInitialDelay(m.toLong(), TimeUnit.MINUTES)
                        .setInputData(Data.Builder().putString("msg", what).build())
                        .build()
                )
                "⏰ $m মিনিট পরে: $what"
            }

            "app_close" -> {
                val name = c.args["name"].orEmpty()
                val pm = ctx.packageManager
                val hit = pm.getInstalledApplications(0).firstOrNull { pm.getApplicationLabel(it).toString().equals(name, true) }
                    ?: pm.getInstalledApplications(0).firstOrNull { pm.getApplicationLabel(it).toString().lowercase().contains(name.lowercase()) }
                when {
                    hit == null -> "❌ '$name' নামে অ্যাপ নেই"
                    !ShizukuBridge.hasPermission() -> "⚠️ বন্ধ করতে Shizuku দরকার"
                    else -> { ShizukuBridge.forceStop(ctx, hit.packageName); "🛑 ${pm.getApplicationLabel(hit)} বন্ধ" }
                }
            }
            "app_list" -> ctx.packageManager.getInstalledApplications(0)
                .map { ctx.packageManager.getApplicationLabel(it).toString() }.sorted().take(40).joinToString(", ")

            "back" -> if (HumayraAccessibilityService.instance?.globalAct("back") == true) "◀️ back" else "⚠️ Accessibility বন্ধ"
            "home" -> if (HumayraAccessibilityService.instance?.globalAct("home") == true) "🏠 home" else "⚠️ Accessibility বন্ধ"
            "recents" -> if (HumayraAccessibilityService.instance?.globalAct("recents") == true) "🗂 recents" else "⚠️ Accessibility বন্ধ"

            "ringer" -> {
                val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                am.ringerMode = if (c.args["silent"] == "1") AudioManager.RINGER_MODE_SILENT else AudioManager.RINGER_MODE_NORMAL
                if (c.args["silent"] == "1") "🔇 সাইলেন্ট" else "🔔 রিং"
            }

            else -> "❓ অজানা টুল " + c.name
        }
    }.getOrElse { "❌ " + c.name + ": " + it.message }
}
