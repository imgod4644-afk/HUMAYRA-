package com.humayra.goddess.core

import android.content.Context

/** মডেল ছাড়াই চেনা কমান্ড ধরে ফেলে। লক্ষ্য ২০০ms-এর নিচে। */
object FastPath {
    private val num = Regex("(\\d{1,3})")
    private fun pct(t: String) = num.find(t)?.groupValues?.get(1)?.toIntOrNull()

    fun match(ctx: Context, raw: String): List<ToolCall>? {
        val t = raw.lowercase().trim()
        if (t.length > 60 || t.isEmpty()) return null

        if (Regex("টর্চ|ফ্ল্যাশ|torch|flash").containsMatchIn(t)) {
            val off = Regex("নেভা|বন্ধ|অফ|off").containsMatchIn(t)
            return listOf(ToolCall("torch", mapOf("on" to if (off) "0" else "1"), Risk.REVERSIBLE))
        }
        if (Regex("ভলিউম|volume|সাউন্ড").containsMatchIn(t)) {
            pct(t)?.let { return listOf(ToolCall("volume", mapOf("pct" to "$it"), Risk.REVERSIBLE)) }
            val d = if (Regex("কমা|কমাও|down").containsMatchIn(t)) "-15" else "15"
            return listOf(ToolCall("volume", mapOf("delta" to d), Risk.REVERSIBLE))
        }

        if (Regex("উজ্জ্বল|ব্রাইটনেস|brightness").containsMatchIn(t)) {
            val p = pct(t) ?: 60
            return listOf(ToolCall("brightness", mapOf("pct" to "$p"), Risk.REVERSIBLE))
        }
        if (Regex("ব্যাটারি|চার্জ|battery").containsMatchIn(t))
            return listOf(ToolCall("battery", emptyMap(), Risk.READ))
        if (Regex("স্টোরেজ|storage|জায়গা").containsMatchIn(t))
            return listOf(ToolCall("storage", emptyMap(), Risk.READ))
        Regex("^(খোল|ওপেন|open|চালু কর)\\s+(.{2,30})$").find(t)?.let {
            return listOf(ToolCall("open_app", mapOf("name" to it.groupValues[2].trim()), Risk.REVERSIBLE))
        }
        return null
    }
}
