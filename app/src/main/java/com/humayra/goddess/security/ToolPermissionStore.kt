package com.humayra.goddess.security

import android.content.Context

enum class ToolPerm { AUTO, ASK, DENY }

object ToolPermissionStore {
    private val autoDefaults = setOf("web_research", "http_fetch", "shizuku_read_screen", "pose", "remember", "reminder", "alarm", "timer", "volume", "flashlight", "media", "open_app", "open_setting", "youtube_play", "browser_search", "keep_screen_on", "create_website", "learn_skill", "shizuku_scroll", "wait_ms")
    private val allManaged = listOf("send_email", "send_sms", "call", "shizuku_tap", "shizuku_type", "shizuku_cmd", "manage_app", "device_control", "http_fetch", "web_research", "shizuku_read_screen", "watch_screen")
    private val dyn = linkedSetOf<String>(); fun register(t: String) { if (t.isNotBlank()) dyn.add(t.lowercase()) }
    fun listTools() = (allManaged + dyn).distinct()
    fun get(ctx: Context, tool: String): ToolPerm {
        val raw = ctx.getSharedPreferences("humayra_tool_perms", 0).getString("tp_${tool.lowercase()}", null)
        if (raw != null) return runCatching { ToolPerm.valueOf(raw) }.getOrDefault(ToolPerm.ASK)
        register(tool); val def = ctx.getSharedPreferences("humayra_tool_perms", 0).getString("tp_default", "ASK"); return if (tool.lowercase() in autoDefaults) ToolPerm.AUTO else runCatching { ToolPerm.valueOf(def ?: "ASK") }.getOrDefault(ToolPerm.ASK)
    }
    fun set(ctx: Context, tool: String, p: ToolPerm) {
        ctx.getSharedPreferences("humayra_tool_perms", 0).edit().putString("tp_${tool.lowercase()}", p.name).apply()
    }
}
