package com.humayra.goddess.core

import android.content.Context

/** মডেল ছাড়া সিদ্ধান্ত: গ্রামার → অ্যাপ নাম → প্রশ্ন। আত্মবিশ্বাস কম হলে অনুমান নয়। */
object LocalBrain {
    data class Decision(val calls: List<ToolCall>, val question: String? = null, val conf: Int = 0)

    fun think(ctx: Context, text: String): Decision? {
        Router.route(text)?.let { return Decision(it.calls, it.question, 90) }
        val words = text.split(" ").map { it.trim() }.filter { it.length >= 3 }
        for (w in words) {
            val h = AppResolve.resolve(ctx, w)
            if (h.isEmpty() || h.first().score < 60) continue
            if (h.size >= 2 && h[0].score - h[1].score <= 10) {
                AppResolve.remember(h)
                return Decision(emptyList(), "কোনটা? " + h.mapIndexed { i, x -> "${i + 1}. ${x.label}" }.joinToString("  "), 70)
            }
            return Decision(listOf(ToolCall("open_app", mapOf("name" to h.first().label), Risk.REVERSIBLE)), null, 60)
        }
        return null
    }
}
