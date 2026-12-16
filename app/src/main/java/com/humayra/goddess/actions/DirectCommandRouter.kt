package com.humayra.goddess.actions

import android.content.Context
import com.humayra.goddess.storage.*
import org.json.*

object DirectCommandRouter {
    fun matchQuick(ctx: Context, rawText: String): List<JSONObject> {
        val t = rawText.trim(); val low = t.lowercase()
        MemoryStore(ctx).getSkills().firstOrNull { low.contains(it.trigger.lowercase()) }?.let { sk ->
            return runCatching { val arr = JSONArray(sk.actionsJson); (0 until arr.length()).mapNotNull { arr.optJSONObject(it) } }.getOrDefault(emptyList())
        }
        ShortcutStore(ctx).match(low)?.let { sc ->
            if (sc.targetType == "app_pkg") return listOf(JSONObject().put("type", "open_app").put("app", sc.payload))
            if (sc.targetType == "shizuku") return listOf(JSONObject().put("type", "shizuku_cmd").put("cmd", sc.payload))
        }
        if (low.contains(" and ") || low.contains(" then ") || low.contains(" এবং ") || low.contains(" আর ")) return emptyList()
        fun dc(s: String, v: String) = JSONObject().put("type", "device_control").put("setting", s).put("value", v)
        val isOff = Regex("\\b(off|disable|band|mute)\\b").containsMatchIn(low) || low.contains("বন্ধ") || low.contains("অফ")
        val isOn = Regex("\\b(on|enable|khol)\\b").containsMatchIn(low) || low.contains("চালু") || low.contains("অন")
        val st = if (isOff) "off" else "on"
        if (isOn || isOff) when {
            low.contains("data") || low.contains("net") || low.contains("ডাটা") || low.contains("নেট") -> return listOf(dc("mobile_data", st))
            low.contains("dark") || low.contains("ডার্ক") -> return listOf(dc("dark_mode", st))
            low.contains("dnd") || low.contains("disturb") -> return listOf(dc("dnd", st))
            low.contains("rotate") -> return listOf(dc("auto_rotate", st))
            low.contains("battery saver") -> return listOf(dc("battery_saver", st))
            low.contains("airplane") || low.contains("flight") -> return listOf(dc("airplane", st))
            low.contains("hotspot") || low.contains("হটস্পট") -> return listOf(dc("hotspot", st))
            low.contains("wifi") || low.contains("ওয়াইফাই") -> return listOf(JSONObject().put("type", "wifi").put("state", st))
            low.contains("bt") || low.contains("bluetooth") || low.contains("ব্লুটুথ") -> return listOf(JSONObject().put("type", "bluetooth").put("state", st))
            low.contains("vpn") -> return listOf(JSONObject().put("type", "vpn_toggle").put("app", if (low.contains("proton")) "Proton VPN" else "").put("state", st))
        }
        if (low.contains("screen on") || low.contains("স্ক্রিন অন")) return listOf(JSONObject().put("type", "keep_screen_on").put("on", !isOff))
        if ((low.contains("email") || low.contains("gmail") || low.contains("ইমেইল")) && !low.contains("?")) { val em = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}").find(t)?.value.orEmpty(); return listOf(JSONObject().put("type", "send_email").put("to", em)) }
        if (low.contains("torch") || low.contains("flashlight") || low.contains("টর্চ")) return listOf(JSONObject().put("type", "flashlight").put("state", if (isOff) "off" else if (isOn) "on" else "toggle"))
        Regex("^(?:vol|volume|ভলিউম)\\s+(\\d{1,3})%?$").find(low)?.let { return listOf(JSONObject().put("type", "volume").put("stream", "media").put("level_percent", it.groupValues[1].toInt())) }
        Regex("^(?:bri|brightness|ব্রাইটনেস)\\s+(\\d{1,3})%?$").find(low)?.let { return listOf(JSONObject().put("type", "brightness").put("level_percent", it.groupValues[1].toInt())) }
        val appQ = when {
            low.startsWith("open ") -> t.substring(5).trim()
            low.startsWith("launch ") -> t.substring(7).trim()
            low.endsWith(" খোলো") -> t.dropLast(5).trim()
            else -> ""
        }
        if (appQ.isNotBlank()) { FuzzyMatch.bestPackage(ctx, appQ)?.let { ShortcutStore(ctx).learn(appQ, "app_pkg", it) }; return listOf(JSONObject().put("type", "open_app").put("app", appQ)) }
        return emptyList()
    }
}
