package com.humayra.goddess.core

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import com.humayra.goddess.shizuku.ShizukuBridge
import kotlinx.coroutines.delay

/** লেখার দুই গতি: দৃশ্যমান (মানুষের মতো) আর নীরব পেস্ট (দ্রুততম)। */
object Input {
    suspend fun visible(ctx: Context, text: String, msPerChar: Long = 35L): String {
        if (!ShizukuBridge.hasPermission()) return "⚠️ Shizuku দরকার"
        if (text.isBlank()) return "❌ লেখার কিছু নেই"
        for (ch in text) {
            val cmd = when (ch) {
                ' ' -> "input keyevent 62"
                '\n' -> "input keyevent 66"
                else -> "input text " + esc(ch.toString())
            }
            ShizukuBridge.runShell(ctx, cmd)
            delay(msPerChar)
        }
        return "⌨️ দৃশ্যমান: ${text.length} অক্ষর"
    }

    suspend fun paste(ctx: Context, text: String): String {
        if (text.isBlank()) return "❌ লেখার কিছু নেই"
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("humayra", text))
        if (!ShizukuBridge.hasPermission()) return "⚠️ Shizuku দরকার"
        ShizukuBridge.runShell(ctx, "input keyevent 279")
        delay(250)
        return "⚡ পেস্ট: ${text.length} অক্ষর"
    }

    private fun esc(s: String) = s.replace(" ", "%s").replace("'", "\\'").replace("\"", "\\\"")
}
