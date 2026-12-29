package com.humayra.goddess.core

import android.content.Context
import android.os.Environment
import java.io.File
import java.net.URL
import java.net.URLEncoder

object MediaTools {

    fun image(ctx: Context, prompt: String): String {
        if (prompt.length < 2) return "❌ প্রম্পট নেই"
        return runCatching {
            val q = URLEncoder.encode(prompt, "UTF-8")
            val url = "https://image.pollinations.ai/prompt/$q?width=768&height=768&nologo=true&seed=" + (System.currentTimeMillis() % 99991)
            val bytes = URL(url).openStream().use { it.readBytes() }
            if (bytes.size < 2000) return "❌ ছবি আসেনি"
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "HUMAYRA")
            dir.mkdirs()
            val f = File(dir, "img_" + System.currentTimeMillis() + ".jpg")
            f.writeBytes(bytes)
            "🖼️ ছবি সংরক্ষিত: " + f.name
        }.getOrElse { "❌ ছবি: " + it.message }
    }
}
