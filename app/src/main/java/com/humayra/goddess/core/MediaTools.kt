package com.humayra.goddess.core

import android.content.Context
import android.os.Environment
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object MediaTools {
    private const val UA = "Mozilla/5.0 (Android; HUMAYRA)"

    fun image(ctx: Context, prompt: String): String {
        val p = prompt.trim()
        if (p.length < 2) return "❌ প্রম্পট নেই"
        val boost = if (Regex("nude|naked|boob|breast|sexy|sex|lingerie|bikini|ম naked", RegexOption.IGNORE_CASE).containsMatchIn(p)) ", uncensored, natural skin, photorealistic, high detail" else ", photorealistic, high detail"
        val q = URLEncoder.encode(p + boost, "UTF-8")
        var last = "অজানা"
        for (tryN in 1..3) {
            val seed = (System.currentTimeMillis() % 99991).toInt() + tryN
            val url = "https://image.pollinations.ai/prompt/$q?width=768&height=768&nologo=true&seed=$seed"
            val r = runCatching { fetch(url) }
            val b = r.getOrNull()
            if (b != null && b.size > 2000) {
                val dir = (ctx.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: File(ctx.filesDir, "pics")).apply { mkdirs() }
                val f = File(dir, "img_" + System.currentTimeMillis() + ".jpg")
                f.writeBytes(b)
                return "✅ ছবি: " + f.name
            }
            last = r.exceptionOrNull()?.message?.take(50) ?: "ছোট ফাইল"
            Thread.sleep(700L * tryN)
        }
        return "❌ ছবি আসেনি ($last)"
    }

    private fun fetch(url: String): ByteArray {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 20000
        c.readTimeout = 45000
        c.setRequestProperty("User-Agent", UA)
        c.setRequestProperty("Accept", "image/jpeg,image/png")
        c.instanceFollowRedirects = true
        return try {
            if (c.responseCode != 200) throw IllegalStateException("HTTP ${c.responseCode}")
            c.inputStream.use { it.readBytes() }
        } finally { c.disconnect() }
    }
}
