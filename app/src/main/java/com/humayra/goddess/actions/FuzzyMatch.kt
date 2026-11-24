package com.humayra.goddess.actions

import android.content.*
import com.humayra.goddess.storage.ShortcutStore
import kotlin.math.min

object FuzzyMatch {
    private val bnPhonetic = mapOf(
        "ফায়ারফক্স" to "firefox", "ফোকাস" to "focus", "ইউটিউব" to "youtube", "হোয়াটসঅ্যাপ" to "whatsapp",
        "টেলিগ্রাম" to "telegram", "ফেসবুক" to "facebook", "ইনস্টাগ্রাম" to "instagram", "ক্রোম" to "chrome",
        "ক্যামেরা" to "camera", "ক্যালকুলেটর" to "calculator", "গ্যালারি" to "gallery", "সেটিংস" to "settings",
        "ফোন" to "phone", "মেসেজ" to "messages", "বিকাশ" to "bkash", "নগদ" to "nagad", "ফ্রি ফায়ার" to "free fire"
    )
    fun installedApps(ctx: Context): List<Pair<String, String>> {
        val pm = ctx.packageManager
        return pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { it.loadLabel(pm).toString() to it.activityInfo.packageName }
            .distinctBy { it.second }.sortedBy { it.first.lowercase() }
    }
    fun installedSummary(ctx: Context, max: Int = 65): String =
        installedApps(ctx).take(max).joinToString(", ") { "${it.first}(${it.second})" }
    fun bestPackage(ctx: Context, raw: String): String? {
        var q = raw.trim().lowercase()
        if (q.isBlank()) return null
        ShortcutStore(ctx).match(q)?.takeIf { it.targetType == "app_pkg" }?.let { return it.payload }
        bnPhonetic.forEach { (k, v) -> if (q.contains(k)) q = q.replace(k, v) }
        val apps = installedApps(ctx)
        apps.firstOrNull { it.first.equals(q, true) || it.second.equals(q, true) }?.let { return it.second }
        val tokens = q.split(Regex("\\s+")).filter { it.length >= 2 }
        apps.firstOrNull { (lbl, pkg) ->
            val l = lbl.lowercase(); val acro = l.split(Regex("[\\s._-]+")).filter { it.isNotEmpty() }.joinToString("") { it.take(1) }
            acro == q || l.split(" ").any { it == q || (q.length >= 3 && it.startsWith(q)) } || pkg.lowercase().split('.').any { it == q }
        }?.let { return it.second }
        apps.firstOrNull { (lbl, pkg) ->
            val l = lbl.lowercase(); val p = pkg.lowercase()
            (tokens.isNotEmpty() && tokens.all { t -> l.contains(t) || p.contains(t) }) || l.contains(q)
        }?.let { return it.second }
        val hit = apps.map { (lbl, pkg) ->
            val words = lbl.lowercase().split(Regex("[\\s._-]+")) + lbl.lowercase()
            Triple(lbl, pkg, words.filter { it.isNotEmpty() }.minOfOrNull { dist(q, it) } ?: 99)
        }.filter { it.third <= maxOf(1, q.length / 3) }.minByOrNull { it.third }?.second
        return hit
    }
    private fun dist(a: String, b: String): Int {
        val dp = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = dp[0]; dp[0] = i
            for (j in 1..b.length) {
                val cur = dp[j]; dp[j] = if (a[i - 1] == b[j - 1]) prev else 1 + min(prev, min(dp[j], dp[j - 1])); prev = cur
            }
        }
        return dp[b.length]
    }
}
