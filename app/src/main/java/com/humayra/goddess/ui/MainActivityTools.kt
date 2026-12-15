package com.humayra.goddess.ui

import android.app.AlertDialog
import android.content.*
import android.net.Uri
import android.provider.Settings
import android.view.WindowManager
import android.webkit.WebView
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.humayra.goddess.security.CyberShield
import com.humayra.goddess.service.*
import com.humayra.goddess.storage.*
import kotlinx.coroutines.*
import okhttp3.*
import org.json.JSONObject
import java.io.File
object MainActivityTools {
    fun setKeepScreen(act: AppCompatActivity, on: Boolean) {
        act.runOnUiThread {
            if (on) act.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            else act.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    fun toggleOverlay(ctx: Context) {
        if (!Settings.canDrawOverlays(ctx)) { ctx.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return }
        val i = Intent(ctx, FloatingOverlayService::class.java); if (FloatingOverlayService.isRunning) ctx.stopService(i) else ContextCompat.startForegroundService(ctx, i)
    }
    fun previewHtml(ctx: Context, title: String, html: String) {
        val wv = WebView(ctx).apply { minimumHeight = (380 * ctx.resources.displayMetrics.density).toInt(); settings.javaScriptEnabled = true; loadDataWithBaseURL(null, html, "text/html", "utf-8", null) }
        AlertDialog.Builder(ctx).setTitle("🌐 $title").setView(wv).setPositiveButton("Close", null).show()
    }
    fun inspectApk(act: AppCompatActivity, u: Uri) = act.lifecycleScope.launch {
        val f = FileImportUtils.copyToInternal(act, u, "tmp")
        AlertDialog.Builder(act).setTitle("📦 APK Inspector").setMessage(CyberShield.inspectApk(act, f)).setPositiveButton("OK") { _, _ -> f.delete() }.show()
    }
    fun showWaEdit(act: AppCompatActivity, id: String, sender: String, draft: String) {
        val et = EditText(act).apply { setText(draft) }
        AlertDialog.Builder(act).setTitle("✏️ Reply to $sender").setView(et).setPositiveButton("Send") { _, _ -> HumayraNotificationService.sendReplyNow(act, id, et.text.toString()) }.setNegativeButton("Cancel", null).show()
    }
    fun checkUpdate(act: AppCompatActivity) = act.lifecycleScope.launch(Dispatchers.IO) {
        val msg = runCatching {
            val r = OkHttpClient().newCall(Request.Builder().url("https://api.github.com/repos/imgod4644-afk/HUMAYRA-/actions/runs?status=success&per_page=1").build()).execute().use { it.body?.string().orEmpty() }
            val run = JSONObject(r).getJSONArray("workflow_runs").getJSONObject(0)
            "Latest Build #${run.optInt("run_number")} (${run.optString("created_at").take(10)})\nCommit: ${run.optString("head_sha").take(7)}"
        }.getOrElse { "Check failed: ${it.message}" }
        withContext(Dispatchers.Main) { AlertDialog.Builder(act).setTitle("🔄 GitHub Build").setMessage(msg).setPositiveButton("GitHub") { _, _ -> act.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/imgod4644-afk/HUMAYRA-/actions"))) }.setNegativeButton("OK", null).show() }
    }
    fun download(act: AppCompatActivity, cfg: AppConfig, kind: String, onSt: (String) -> Unit, onAv: (File) -> Unit) {
        var j: Job? = null; val tv = TextView(act).apply { text = "Starting..."; setPadding(48, 36, 48, 24) }
        val dlg = AlertDialog.Builder(act).setTitle("⬇️ Downloading").setView(tv).setNegativeButton("Cancel") { _, _ -> j?.cancel() }.setCancelable(false).show()
        fun p(s: String) = act.runOnUiThread { onSt(s); tv.text = s }
        j = act.lifecycleScope.launch {
            val res = when (kind) {
                "avatar" -> ModelDownloader.download(act, ModelDownloader.GLB_TEST_SAMPLE, "avatars", "RobotExpressive.glb", ::p).map { f -> cfg.addAvatar(AvatarProfile("Sample Rig", "Sample", f.absolutePath)); cfg.activeAvatarPath = f.absolutePath; onAv(f); "✅ Sample Loaded" }
                "text_model" -> ModelDownloader.download(act, ModelDownloader.LLAMA_1B, "models", "Llama-3.2-1B-Q4.gguf", ::p).map { f -> cfg.localTextModelPath = f.absolutePath; "✅ Llama-1B Ready" }
                else -> {
                    val r1 = ModelDownloader.download(act, ModelDownloader.SMOL_VLM, "models", "SmolVLM-500M-Q8.gguf", ::p)
                    if (r1.isFailure) Result.failure(r1.exceptionOrNull()!!) else { cfg.localVisionModelPath = r1.getOrThrow().absolutePath; ModelDownloader.download(act, ModelDownloader.SMOL_MM, "models", "mmproj-SmolVLM-Q8.gguf", ::p).map { f -> cfg.localVisionMmprojPath = f.absolutePath; "✅ Vision Ready" } }
                }
            }
            val m = res.getOrElse { "❌ ${it.message}" }; tv.text = m; onSt(m); dlg.setCancelable(true); dlg.getButton(AlertDialog.BUTTON_NEGATIVE)?.text = "Close"
        }
    }
}
