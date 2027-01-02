package com.humayra.goddess.core

/** নেট ছাড়া, মডেল ছাড়া কমান্ড বোঝার গ্রামার। */
object Grammar {
    private const val BN = "০১২৩৪৫৬৭৮৯"

    private fun norm(raw: String): String {
        var s = raw.lowercase().trim()
        for (i in BN.indices) s = s.replace(BN[i], ('0' + i))
        return s.replace(Regex("\\s+"), " ")
    }

    private val ON = Regex("জ্বাল|চালু|অন|on|দাও")
    private val OFF = Regex("নেভা|বন্ধ|অফ|off|লুকা")

    private data class Rule(
        val cat: String,
        val act: String,
        val rx: Regex,
        val slots: (MatchResult) -> Map<String, String> = { emptyMap() }
    )

    private val rules = listOf(
        Rule("READ", "battery", Regex("ব্যাটারি|চার্জ|battery")),
        Rule("READ", "storage", Regex("স্টোরেজ|জায়গা|storage|খালি")),
        Rule("READ", "ram", Regex("\\bram\\b|মেমরি")),
        Rule("READ", "temp", Regex("তাপ|গরম|temperature")),
        Rule("READ", "network", Regex("নেট|ইন্টারনেট|wifi|ওয়াইফাই")),
        Rule("DO", "type_visible", Regex("(?:টাইপ করে দেখাও|দেখিয়ে লেখ|type slowly)\\s*(.*)")),
        Rule("DO", "type_paste", Regex("(?:পেস্ট কর|দ্রুত লেখ|type fast)\\s*(.*)")),
        Rule("READ", "app_index", Regex("কত ?অ্যাপ|অ্যাপ কয়টা|app count|মোট অ্যাপ")),
        Rule("READ", "selfcheck", Regex("সেলফ ?টেস্ট|self ?test|selftest|নিজেকে পরীক্ষা")),
        Rule("READ", "screenshot", Regex("স্ক্রিনশট|screenshot")),
        Rule("READ", "screen", Regex("স্ক্রিনে কী|পর্দায় কী|স্ক্রিন পড়")),

        Rule("DO", "torch", Regex("(on|off|জ্বাল|নেভা|চালু|বন্ধ)?\\s*(?:টর্চ|ফ্ল্যাশ|torch|flash|turch|লাইট)(.*)")) { m ->
            mapOf("on" to if (OFF.containsMatchIn(m.groupValues[1] + " " + m.groupValues[2])) "0" else "1")
        },
        Rule("DO", "volume", Regex("(?:ভলিউম|সাউন্ড|volume)(.*)")) { m ->
            val v = Regex("(\\d{1,3})").find(m.groupValues[1])?.groupValues?.get(1)?.toIntOrNull()
            when {
                v != null -> mapOf("pct" to v.coerceIn(0, 100).toString())
                Regex("মিউট|চুপ|mute").containsMatchIn(m.groupValues[1]) -> mapOf("pct" to "0")
                Regex("কমা|কমাও|down").containsMatchIn(m.groupValues[1]) -> mapOf("delta" to "-15")
                else -> mapOf("delta" to "15")
            }
        },
        Rule("DO", "brightness", Regex("(?:উজ্জ্বল|ব্রাইটনেস|brightness)(.*)")) { m ->
            mapOf("pct" to (Regex("(\\d{1,3})").find(m.groupValues[1])?.groupValues?.get(1)?.toIntOrNull() ?: 60).toString())
        },
        Rule("DO", "dnd", Regex("(?:ডু নট|dnd|বিরক্ত করো না)(.*)")) { m ->
            mapOf("on" to if (OFF.containsMatchIn(m.groupValues[1])) "0" else "1")
        },

        Rule("APP", "open", Regex("(?:খোল|ওপেন|open|চালু কর)\\s+(.{2,30})")) { m ->
            mapOf("name" to m.groupValues[1].trim())
        },
        Rule("APP", "close", Regex("(?:বন্ধ কর|close|kill)\\s+(.{2,30})")) { m ->
            mapOf("name" to m.groupValues[1].trim())
        },
        Rule("APP", "list", Regex("(?:অ্যাপ|app)\\s*(?:তালিকা|list)")),

        Rule("SCREEN", "back", Regex("^ব্যাক$|\\bback\\b")),
        Rule("SCREEN", "home", Regex("^হোম$|\\bhome\\b")),
        Rule("SCREEN", "recents", Regex("রিসেন্ট|recents")),
        Rule("SCREEN", "tap", Regex("(?:ট্যাপ|চাপ|tap|click)\\s+(.{2,40})")) { m ->
            mapOf("label" to m.groupValues[1].trim())
        },
        Rule("SCREEN", "scroll", Regex("স্ক্রল|scroll|নিচে নামাও")) { m ->
            mapOf("dir" to if (Regex("উপরে|up").containsMatchIn(m.groupValues[1])) "up" else "down")
        },

        Rule("NOTE", "add", Regex("(?:নোট|note)\\s*(?:লেখ|কর|add)\\s*(.*)")) { m ->
            mapOf("text" to m.groupValues[1].trim())
        },
        Rule("NOTE", "read", Regex("(?:নোট|note)\\s*(?:পড়|দেখাও|read)")),

        Rule("REMIND", "in", Regex("(\\d{1,3})\\s*(মিনিট|min|ঘণ্টা|hour)\\s*পরে\\s*(?:মনে করাও|রিমাইন্ড|remind)?(.*)")) { m ->
            val n = m.groupValues[1].toIntOrNull() ?: 0
            val mins = if (Regex("ঘণ্টা|hour").containsMatchIn(m.groupValues[2])) n * 60 else n
            mapOf("minutes" to mins.toString(), "what" to m.groupValues[3].trim())
        },

        Rule("FILE", "list", Regex("(?:ফাইল|file)\\s*(?:তালিকা|list)\\s*(.*)")) { m ->
            mapOf("path" to m.groupValues[1].trim())
        },
        Rule("FILE", "find", Regex("(?:ফাইল|file)\\s*(?:খোঁজ|find)\\s*(.{2,40})")) { m ->
            mapOf("query" to m.groupValues[1].trim())
        }
    )

    fun parse(raw: String): List<Intent> {
        val t = norm(raw)
        if (t.isEmpty() || t.length > 120) return emptyList()
        val out = mutableListOf<Intent>()
        for (r in rules) {
            val m = r.rx.find(t) ?: continue
            val sl = r.slots(m)
            val conf = if (sl.values.any { it.isNotBlank() }) 90 else 70
            out.add(Intent(r.cat, r.act, sl, raw, conf))
        }
        return out.sortedByDescending { it.confidence }.take(3)
    }

    /** শীর্ষ দুই সমান confidence কিন্তু আলাদা কাজ — রাউটার প্রশ্ন করবে। */
    fun isTie(list: List<Intent>): Boolean =
        list.size >= 2 && list[0].confidence == list[1].confidence && list[0].action != list[1].action
}
