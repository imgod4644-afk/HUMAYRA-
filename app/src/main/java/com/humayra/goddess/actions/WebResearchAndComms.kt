package com.humayra.goddess.actions

import android.content.*
import android.net.Uri
import kotlinx.coroutines.*
import okhttp3.*
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
object WebResearchAndComms {
    private val http = OkHttpClient.Builder().connectTimeout(6, TimeUnit.SECONDS).readTimeout(8, TimeUnit.SECONDS).build()
    fun sendEmail(ctx: Context, to: String = "", sub: String = "", body: String = ""): String {
        val u = "mailto:${Uri.encode(to.trim())}?subject=${Uri.encode(sub)}&body=${Uri.encode(body)}"
        val i = Intent(Intent.ACTION_SENDTO, Uri.parse(u)).apply { if (to.isNotBlank()) putExtra(Intent.EXTRA_EMAIL, arrayOf(to.trim())); if (sub.isNotBlank()) putExtra(Intent.EXTRA_SUBJECT, sub); if (body.isNotBlank()) putExtra(Intent.EXTRA_TEXT, body); addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        if (runCatching { ctx.startActivity(i) }.isSuccess) return "✉️ Email composer opened${if (to.isNotBlank()) " ($to)" else ""}"
        val fb = Intent(Intent.ACTION_SEND).apply {
            type = "message/rfc822"; if (to.isNotBlank()) putExtra(Intent.EXTRA_EMAIL, arrayOf(to.trim()))
            if (sub.isNotBlank()) putExtra(Intent.EXTRA_SUBJECT, sub); if (body.isNotBlank()) putExtra(Intent.EXTRA_TEXT, body)
        }
        return runCatching { ctx.startActivity(Intent.createChooser(fb, "Send Email").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); "✉️ Email opened" }
            .getOrElse { "❌ কোনো Email/Gmail অ্যাপ পাওয়া যায়নি" }
    }
    fun sendSms(ctx: Context, to: String = "", body: String = ""): String {
        val i = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(to.trim())}")).putExtra("sms_body", body).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { ctx.startActivity(i); "💬 SMS composer opened" }.getOrElse { "❌ SMS অ্যাপ পাওয়া যায়নি" }
    }
    suspend fun researchOnline(query: String): String = withContext(Dispatchers.IO) {
        val q = query.trim(); if (q.isBlank()) return@withContext "❌ Search query ফাঁকা"
        val enc = URLEncoder.encode(q, "UTF-8")
        val ddg = runCatching {
            val r = Request.Builder().url("https://api.duckduckgo.com/?q=$enc&format=json&no_html=1&skip_disambig=1").header("User-Agent", "HUMAYRA/3.0").build()
            http.newCall(r).execute().use { res ->
                val o = JSONObject(res.body?.string().orEmpty())
                val abs = o.optString("AbstractText").trim()
                val ans = o.optString("Answer").trim()
                listOf(ans, abs).filter { it.isNotBlank() }.joinToString("\n")
            }
        }.getOrDefault("")
        if (ddg.isNotBlank()) return@withContext "🌐 $ddg"
        val wiki = runCatching {
            val sReq = Request.Builder().url("https://en.wikipedia.org/w/api.php?action=opensearch&search=$enc&limit=2&format=json").header("User-Agent", "HUMAYRA/3.0").build()
            val title = http.newCall(sReq).execute().use { res -> org.json.JSONArray(res.body?.string().orEmpty()).optJSONArray(1)?.optString(0).orEmpty() }
            if (title.isBlank()) "" else {
                val sumReq = Request.Builder().url("https://en.wikipedia.org/api/rest_v1/page/summary/${URLEncoder.encode(title.replace(" ", "_"), "UTF-8")}").header("User-Agent", "HUMAYRA/3.0").build()
                http.newCall(sumReq).execute().use { r -> JSONObject(r.body?.string().orEmpty()).optString("extract").trim() }
            }
        }.getOrDefault("")
        if (wiki.isNotBlank()) "🌐 $wiki" else "❌ সরাসরি উত্তর মেলেনি — ব্রাউজার সার্চ বা শক্তিশালী Cloud Key ব্যবহার করুন।"
    }
}
