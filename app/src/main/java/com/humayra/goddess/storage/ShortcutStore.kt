package com.humayra.goddess.storage

import android.content.Context
import com.humayra.goddess.security.CryptoVault
import org.json.*
import java.io.File

data class LearnedShortcut(val trigger: String, val targetType: String, val payload: String, val hits: Int = 1)

class ShortcutStore(ctx: Context) {
    private val file = File(ctx.filesDir, "godgod_shortcuts.json")
    @Synchronized fun all(): List<LearnedShortcut> {
        if (!file.exists()) return emptyList()
        val raw = CryptoVault.decrypt(file.readText()).ifBlank { return emptyList() }
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }.map { o ->
            LearnedShortcut(o.optString("t"), o.optString("k"), o.optString("p"), o.optInt("h", 1))
        }
    }
    @Synchronized fun learn(trigger: String, targetType: String, payload: String) {
        val t = trigger.trim().lowercase(); if (t.length < 2 || payload.isBlank()) return
        val cur = all().toMutableList()
        val idx = cur.indexOfFirst { it.trigger == t }
        if (idx >= 0) cur[idx] = cur[idx].copy(targetType = targetType, payload = payload, hits = cur[idx].hits + 1)
        else cur.add(LearnedShortcut(t, targetType, payload, 1))
        val arr = JSONArray().apply { cur.takeLast(80).forEach { put(JSONObject().put("t", it.trigger).put("k", it.targetType).put("p", it.payload).put("h", it.hits)) } }
        file.writeText(CryptoVault.encrypt(arr.toString()))
    }
    fun match(input: String): LearnedShortcut? {
        val q = input.trim().lowercase()
        return all().firstOrNull { it.trigger == q } ?: all().filter { q.contains(it.trigger) && it.trigger.length >= 3 }.maxByOrNull { it.trigger.length }
    }
    @Synchronized fun clear() { if (file.exists()) file.delete() }
}
