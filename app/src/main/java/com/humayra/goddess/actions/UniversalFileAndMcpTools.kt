package com.humayra.goddess.actions

import android.content.*
import android.net.Uri
import kotlinx.coroutines.*
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.*
import java.io.*
import java.util.concurrent.TimeUnit
import java.util.zip.*
object UniversalFileAndMcpTools {
    private val http = OkHttpClient.Builder().connectTimeout(8, TimeUnit.SECONDS).readTimeout(15, TimeUnit.SECONDS).build()
    private fun safeFile(ctx: Context, rel: String): File {
        val base = File(ctx.filesDir, "workspace").apply { mkdirs() }
        val clean = rel.replace("..", "").trimStart('/')
        return File(base, clean.ifBlank { "." })
    }
    fun fileOp(ctx: Context, op: String, path: String, content: String, target: String, cb: ActionCallbacks): String {
        val f = safeFile(ctx, path)
        return when (op.lowercase()) {
            "list" -> f.listFiles()?.joinToString("\n") { "${if (it.isDirectory) "📁" else "📄"} ${it.name} (${it.length()}B)" }?.ifBlank { "Empty" } ?: "❌ Not a dir"
            "read" -> if (f.exists() && f.isFile) f.readText().take(3500) else "❌ Not found: ${f.name}"
            "write" -> { f.parentFile?.mkdirs(); f.writeText(content); "✅ Wrote ${f.name} (${content.length} chars)" }
            "append" -> { f.parentFile?.mkdirs(); f.appendText(content); "✅ Appended ${f.name}" }
            "mkdir" -> { f.mkdirs(); "✅ Dir: ${f.name}" }
            "find" -> safeFile(ctx, ".").walkTopDown().filter { it.name.contains(path, true) }.take(25).joinToString("\n") { it.name }.ifBlank { "No match" }
            "zip" -> { val out = safeFile(ctx, target.ifBlank { "${f.name}.zip" }); ZipOutputStream(FileOutputStream(out)).use { z -> val fs = if (f.isDirectory) f.listFiles()?.toList().orEmpty() else listOf(f); fs.filter { it.isFile }.forEach { x -> z.putNextEntry(ZipEntry(x.name)); x.inputStream().use { it.copyTo(z) }; z.closeEntry() } }; "✅ Zipped: ${out.name}" }
            "delete" -> { cb.onConfirmRequired("Delete workspace file '${f.name}'?") { f.deleteRecursively() }; "⏳ Confirm delete ${f.name}" }
            else -> "❌ Unknown file op: $op"
        }
    }
    fun androidIntent(ctx: Context, act: String, uri: String, mime: String, pkg: String, txt: String, sub: String): String = runCatching {
        val i = Intent(act.ifBlank { Intent.ACTION_VIEW }).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (uri.isNotBlank() && mime.isNotBlank()) i.setDataAndType(Uri.parse(uri), mime)
        else if (uri.isNotBlank()) i.data = Uri.parse(uri) else if (mime.isNotBlank()) i.type = mime
        if (pkg.isNotBlank()) i.setPackage(pkg); if (txt.isNotBlank()) i.putExtra(Intent.EXTRA_TEXT, txt)
        if (sub.isNotBlank()) i.putExtra(Intent.EXTRA_SUBJECT, sub)
        ctx.startActivity(i); "✅ Intent launched: ${i.action}"
    }.getOrElse { "❌ Intent failed: ${it.message}" }
    suspend fun mcpCall(url: String, method: String = "tools/call", name: String = "", argsJson: String = "{}"): String = withContext(Dispatchers.IO) {
        val u = url.trim(); if (!u.startsWith("http")) return@withContext "❌ Invalid MCP URL"
        val p = JSONObject().apply { if (name.isNotBlank()) put("name", name); put("arguments", runCatching { JSONObject(argsJson) }.getOrDefault(JSONObject())) }
        val rpc = JSONObject().put("jsonrpc", "2.0").put("id", 1).put("method", method).put("params", p)
        val req = Request.Builder().url(u).post(rpc.toString().toRequestBody("application/json".toMediaType())).build()
        runCatching { http.newCall(req).execute().use { r -> "MCP HTTP ${r.code}: ${r.body?.string().orEmpty().take(1800)}" } }.getOrElse { "❌ MCP err: ${it.message}" }
    }
}
