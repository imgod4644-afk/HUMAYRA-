package com.humayra.goddess.core

import android.content.Context
import kotlin.math.abs

/** অ্যাপের নাম অনুমান: হুবহু → উপনাম → আংশিক → ফোনেটিক স্কেলিটন → সম্পাদনা-দূরত্ব → ব্যবহার। */
object AppResolve {
    data class Hit(val pkg: String, val label: String, val score: Int)

    private val alias = mapOf(
        "fb" to "facebook", "yt" to "youtube", "wa" to "whatsapp", "wp" to "whatsapp",
        "ig" to "instagram", "tg" to "telegram", "ফেসবুক" to "facebook",
        "ইউটিউব" to "youtube", "হোয়াটসঅ্যাপ" to "whatsapp", "মেসেঞ্জার" to "messenger"
    )
    private var lastHits: List<Hit> = emptyList()

    fun remember(h: List<Hit>) { lastHits = h }
    fun pickNumber(t: String): String? {
        if (lastHits.isEmpty()) return null
        val n = when (t.trim()) {
            "1", "১", "এক", "one", "এক নম্বর" -> 1
            "2", "২", "দুই", "দু", "two", "দুই নম্বর" -> 2
            "3", "৩", "তিন", "three", "তিন নম্বর" -> 3
            "4", "৪", "চার", "four", "চার নম্বর" -> 4
            else -> return null
        }
        val h = lastHits.getOrNull(n - 1) ?: return null
        lastHits = emptyList()
        return h.label
    }

    private fun skel(s: String): String {
        val f = BengaliRomanizer.fold(s.lowercase())
        val b = StringBuilder()
        for (c in f) {
            if (!c.isLetter()) continue
            val k = when (c) {
                'b', 'p', 'v', 'f' -> 'p'
                'd', 't', 'z', 'j' -> 't'
                'k', 'q', 'g', 'c', 'x' -> 'k'
                's', 'h' -> 's'
                'r', 'l' -> 'l'
                'n', 'm' -> 'n'
                else -> c
            }
            if (k in "aeiou") continue
            if (b.isNotEmpty() && b.last() == k) continue
            b.append(k)
        }
        return b.toString()
    }

    private fun edit(a: String, b: String, cap: Int): Int {
        if (abs(a.length - b.length) > cap) return cap + 1
        var prev = IntArray(b.length + 1) { it }
        var cur = IntArray(b.length + 1)
        for (i in 1..a.length) {
            cur[0] = i
            var rowMin = cur[0]
            for (j in 1..b.length) {
                val c = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + c)
                if (cur[j] < rowMin) rowMin = cur[j]
            }
            if (rowMin > cap) return cap + 1
            val t = prev; prev = cur; cur = t
        }
        return prev[b.length]
    }

    fun resolve(ctx: Context, raw: String): List<Hit> {
        val q = raw.trim().lowercase()
        if (q.isBlank()) return emptyList()
        val pm = ctx.packageManager
        val target = alias[q] ?: q
        val qs = skel(target)
        val out = mutableListOf<Hit>()
        for (ai in pm.getInstalledApplications(0)) {
            if (pm.getLaunchIntentForPackage(ai.packageName) == null) continue
            val label = pm.getApplicationLabel(ai).toString()
            val l = label.lowercase()
            val ls = skel(l)
            var sc = when {
                l == target -> 100
                alias.containsValue(l) && alias[q] == l -> 95
                l.startsWith(target) -> 80
                l.contains(target) -> 70
                qs.isNotEmpty() && ls == qs -> 60
                qs.isNotEmpty() && edit(qs, ls, 2) == 1 -> 50
                qs.isNotEmpty() && edit(qs, ls, 2) == 2 -> 40
                else -> 0
            }
            if (sc > 0) {
                sc += (ctx.getSharedPreferences("app_use", 0).getInt(ai.packageName, 0)).coerceAtMost(15)
                out.add(Hit(ai.packageName, label, sc))
            }
        }
        return out.sortedByDescending { it.score }.take(4)
    }

    fun bump(ctx: Context, pkg: String) {
        val sp = ctx.getSharedPreferences("app_use", 0)
        sp.edit().putInt(pkg, sp.getInt(pkg, 0) + 1).apply()
    }
}
