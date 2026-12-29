package com.humayra.goddess.core

import android.content.Context

/** মডেল ছাড়াই চেনা কমান্ড ধরে ফেলে। */
object FastPath {

    @Volatile private var lastTool: String? = null

    private val bnDigits = "০১২৩৪৫৬৭৮৯"
    private val enDigits = "0123456789"

    private val rawNum = listOf(
        "একশ" to 100, "hundred" to 100, "হান্ড্রেড" to 100,
        "নব্বই" to 90, "ninety" to 90, "নাইনটি" to 90,
        "আশি" to 80, "eighty" to 80, "এইটি" to 80,
        "সত্তর" to 70, "seventy" to 70, "সেভেন্টি" to 70,
        "ষাট" to 60, "sixty" to 60, "সিক্সটি" to 60,
        "পঞ্চাশ" to 50, "fifty" to 50, "ফিফটি" to 50,
        "চল্লিশ" to 40, "forty" to 40, "ফোর্টি" to 40,
        "ত্রিশ" to 30, "thirty" to 30, "থার্টি" to 30,
        "পঁচিশ" to 25, "টোয়েন্টি" to 20, "twenty" to 20,
        "পনেরো" to 15, "fifteen" to 15, "ফিফটিন" to 15,
        "দশ" to 10, "ten" to 10, "টেন" to 10
    )

    private val numLex: Map<String, Int> = rawNum.associate { BengaliRomanizer.fold(it.first) to it.second }

    private val offRx = Regex("(off|বন্ধ|অফ|নেভা|নিভা|নিভাও)")
    private val onRx = Regex("(on|চালু|জ্বালা|জ্বালাও|চালাও)")

    private fun norm(raw: String): String {
        var s = raw.lowercase().trim()
        for (i in 0..9) s = s.replace(bnDigits[i], enDigits[i])
        return s
    }

    private fun num(t: String): Int? {
        Regex("(\\d{1,3})").find(t)?.let { return it.groupValues[1].toIntOrNull() }
        BengaliNum.parse(t)?.let { return it }; val f = BengaliRomanizer.fold(t)
        numLex[f]?.let { return it }
        for ((w, v) in numLex) if (w.length >= 3 && f.contains(w)) return v
        return null
    }

    private fun stripWords(raw: String): String = raw
        .replace(Regex("(?i)(একটা|একটি|ছবি|ইমেজ|তৈরি|বানা|বানাও|বানিয়ে|আঁক|আঁকো|generate|image|draw|make|কর|দাও|please|একটু)"), " ")
        .replace(Regex("\\s+"), " ").trim()

    private fun applyLast(on: Boolean): List<ToolCall>? {
        return when (lastTool) {
            "torch" -> listOf(ToolCall("torch", mapOf("on" to if (on) "1" else "0"), Risk.REVERSIBLE))
            "volume" -> listOf(ToolCall("volume", mapOf("delta" to if (on) "15" else "-15"), Risk.REVERSIBLE))
            "brightness" -> listOf(ToolCall("brightness", mapOf("pct" to if (on) "85" else "25"), Risk.REVERSIBLE))
            else -> null
        }
    }

    fun match(ctx: Context, raw: String): List<ToolCall>? {
        val t = norm(raw)
        if (t.length > 70 || t.isEmpty()) return null

        if (Regex("টর্চ|ফ্ল্যাশ|torch|flash").containsMatchIn(t)) {
            val off = offRx.containsMatchIn(t)
            lastTool = "torch"
            return listOf(ToolCall("torch", mapOf("on" to if (off) "0" else "1"), Risk.REVERSIBLE))
        }
        if (Regex("ভলিউম|volume|সাউন্ড|sound").containsMatchIn(t)) {
            num(t)?.let { return listOf(ToolCall("volume", mapOf("pct" to "$it"), Risk.REVERSIBLE)) }
            val off = Regex("কমা|কমাও|কমিয়ে|down|লো").containsMatchIn(t)
            lastTool = "volume"
            return listOf(ToolCall("volume", mapOf("delta" to if (off) "-15" else "15"), Risk.REVERSIBLE))
        }
        if (Regex("উজ্জ্বল|ব্রাইটনেস|brightness").containsMatchIn(t)) {
            val p = num(t) ?: 60
            lastTool = "brightness"
            return listOf(ToolCall("brightness", mapOf("pct" to "$p"), Risk.REVERSIBLE))
        }
        if (Regex("ব্যাটারি|চার্জ|battery").containsMatchIn(t)) return listOf(ToolCall("battery", emptyMap(), Risk.READ))
        if (Regex("স্টোরেজ|storage|জায়গা").containsMatchIn(t)) return listOf(ToolCall("storage", emptyMap(), Risk.READ))
        if (Regex("ছবি|ইমেজ|image|draw|আঁক").containsMatchIn(t)) {
            val p = stripWords(raw)
            if (p.length >= 2) {
                lastTool = "image"
                return listOf(ToolCall("image", mapOf("prompt" to p), Risk.REVERSIBLE))
            }
        }
        Regex("^(?:খোল|ওপেন|open|চালু কর|লঞ্চ|launch)\\s+(.{2,60})$").find(t)?.let {
            lastTool = "open_app"
            return listOf(ToolCall("open_app", mapOf("name" to it.groupValues[1].trim()), Risk.REVERSIBLE))
        }
        if (t.length <= 24) {
            val off = offRx.containsMatchIn(t)
            val on = onRx.containsMatchIn(t)
            if (off || on) applyLast(on && !off)?.let { return it }
        }
        return null
    }
}
