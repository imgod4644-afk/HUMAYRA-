package com.humayra.goddess.core

/** লগ বা ক্লাউডে যাওয়ার আগে সিক্রেট ঢেকে দেয়। */
object Redactor {
    private val keys = listOf(
        Regex("""AIza[0-9A-Za-z_\-]{20,}"""),
        Regex("""AQ\.[0-9A-Za-z_\-]{20,}"""),
        Regex("""gsk_[0-9A-Za-z]{20,}"""),
        Regex("""sk-[A-Za-z0-9\-_]{16,}"""),
        Regex("""Bearer\s+[A-Za-z0-9\-_.]{16,}""")
    )
    private val pii = listOf(
        Regex("""\b\d{13,19}\b"""),
        Regex("""[\w.+-]+@[\w-]+\.[\w.]+""")
    )
    fun clean(s: String): String {
        var out = s
        keys.forEach { out = it.replace(out, "«key»") }
        pii.forEach { out = it.replace(out, "«pii»") }
        return out
    }
}
