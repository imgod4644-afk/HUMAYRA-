package com.humayra.goddess.actions

import android.content.*
import com.humayra.goddess.shizuku.ShizukuBridge
import kotlinx.coroutines.*
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit
object JarvisAgentTools {
    private val http = OkHttpClient.Builder().connectTimeout(8, TimeUnit.SECONDS).readTimeout(12, TimeUnit.SECONDS).build()
    suspend fun httpFetch(url: String, method: String = "GET", body: String = ""): String = withContext(Dispatchers.IO) {
        val u = url.trim(); if (!u.startsWith("http://") && !u.startsWith("https://")) return@withContext "❌ Invalid URL"
        val rb = Request.Builder().url(u).header("User-Agent", "HUMAYRA-JARVIS/3.0")
        if (method.equals("POST", true)) rb.post(body.toRequestBody("application/json".toMediaType()))
        runCatching {
            http.newCall(rb.build()).execute().use { res ->
                val raw = res.body?.string().orEmpty().replace(Regex("<script[\\s\\S]*?</script>|<style[\\s\\S]*?</style>|<[^>]+>"), " ").replace(Regex("\\s{2,}"), " ").trim()
                "HTTP ${res.code}: ${raw.take(1600)}"
            }
        }.getOrElse { "❌ HTTP err: ${it.message}" }
    }
    fun manageApp(ctx: Context, q: String, op: String, cb: ActionCallbacks): String {
        val pkg = FuzzyMatch.bestPackage(ctx, q) ?: q.trim()
        if (pkg.isBlank() || pkg == ctx.packageName || pkg == "com.android.systemui") return "❌ Restricted pkg"
        if (op.equals("info", true)) return runCatching { val pi = ctx.packageManager.getPackageInfo(pkg, 0); "📦 $pkg v${pi.versionName}" }.getOrElse { "❌ Not found: $pkg" }
        if (op.equals("force_stop", true)) return SafeActionGates.confirmForceStop(ctx, pkg, cb)
        if (!ShizukuBridge.hasPermission()) return DeviceSettingsRedirect.openExactSetting(ctx, "app_details")
        val en = op.equals("enable", true)
        cb.onConfirmRequired("$pkg -> ${if (en) "Enable" else "Disable"}?") { CoroutineScope(Dispatchers.IO).launch { ShizukuBridge.runShell(ctx, "pm ${if (en) "enable" else "disable-user --user 0"} $pkg") } }
        return "⏳ Confirm app $op"
    }
}
