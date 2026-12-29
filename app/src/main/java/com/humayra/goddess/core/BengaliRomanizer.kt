package com.humayra.goddess.core


/** বাংলা থেকে ল্যাটিন রূপান্তর। তালিকা নয়, নিয়ম। */
object BengaliRomanizer {

    private val hasanta = "্"[0]
    private val nukta = "়"[0]
    private val chandrabindu = "ঁ"[0]
    private val space = " "[0]

    private val cons: Map<Char, String> = listOf(
        "ক" to "k", "খ" to "kh", "গ" to "g", "ঘ" to "gh", "ঙ" to "ng",
        "চ" to "ch", "ছ" to "chh", "জ" to "j", "ঝ" to "jh", "ঞ" to "n",
        "ট" to "t", "ঠ" to "th", "ড" to "d", "ঢ" to "dh", "ণ" to "n",
        "ত" to "t", "থ" to "th", "দ" to "d", "ধ" to "dh", "ন" to "n",
        "প" to "p", "ফ" to "ph", "ব" to "b", "ভ" to "bh", "ম" to "m",
        "য" to "j", "র" to "r", "ল" to "l", "শ" to "sh", "ষ" to "sh",
        "স" to "s", "হ" to "h", "ৎ" to "t", "ং" to "ng", "ঃ" to "h"
    ).associate { it.first[0] to it.second }

    private val indep: Map<Char, String> = listOf(
        "অ" to "o", "আ" to "a", "ই" to "i", "ঈ" to "i", "উ" to "u",
        "ঊ" to "u", "ঋ" to "ri", "এ" to "e", "ঐ" to "oi", "ও" to "o", "ঔ" to "ou"
    ).associate { it.first[0] to it.second }

    private val sign: Map<Char, String> = listOf(
        "া" to "a", "ি" to "i", "ী" to "i", "ু" to "u", "ূ" to "u",
        "ৃ" to "ri", "ে" to "e", "ৈ" to "oi", "ো" to "o", "ৌ" to "ou"
    ).associate { it.first[0] to it.second }

    fun romanize(src: String): String {
        val w = src.replace("ড়", "r").replace("ঢ়", "rh").replace("য়", "y")
        val sb = StringBuilder(w.length + 8)
        var i = 0
        while (i < w.length) {
            val ch = w[i]
            val c = cons[ch]
            if (c != null) {
                sb.append(c)
                val nx = if (i + 1 < w.length) w[i + 1] else space
                when {
                    nx == hasanta -> i += 1
                    sign.containsKey(nx) -> { sb.append(sign[nx]); i += 1 }
                    else -> sb.append("o")
                }
            } else if (indep.containsKey(ch)) {
                sb.append(indep[ch])
            } else if (sign.containsKey(ch)) {
                sb.append(sign[ch])
            } else if (ch != hasanta && ch != nukta && ch != chandrabindu) {
                sb.append(ch)
            }
            i += 1
        }
        return sb.toString()
    }

    fun fold(src: String): String {
        val r = romanize(src.lowercase()).replace(Regex("[^a-z0-9]+"), "")
        val sb = StringBuilder(r.length)
        var last = space
        for (c in r) { if (c != last) sb.append(c); last = c }
        return sb.toString()
    }
}
