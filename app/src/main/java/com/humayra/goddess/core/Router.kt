package com.humayra.goddess.core

/** গ্রামারের Intent -> ToolBus কল। অচেনা হলে null। */
object Router {
    data class Route(val calls: List<ToolCall>, val question: String? = null)

    private val map = mapOf(
        "battery" to "battery", "storage" to "storage", "ram" to "ram",
        "temp" to "temp", "network" to "network",
        "torch" to "torch", "volume" to "volume", "brightness" to "brightness",
        "note_add" to "note_add", "note_read" to "note_read",
        "file_list" to "file_list", "file_find" to "file_find",
        "remind_in" to "remind_in", "open" to "open_app", "close" to "app_close",
        "list" to "app_list", "back" to "back", "home" to "home", "recents" to "recents",
        "selfcheck" to "selfcheck", "app_index" to "app_index", "type_visible" to "type_visible", "type_paste" to "type_paste", "sh" to "sh"
    )

    private val onW = Regex("\\bon\\b|জ্বাল|চালু")
    private val offW = Regex("\\boff\\b|নেভা|বন্ধ")
    private val devW = Regex("টর্চ|torch|turch|flash|ফ্ল্যাশ|লাইট|ভলিউম|volume|উজ্জ্বল|brightness")
    private var lastTool: String? = null

    fun route(text: String): Route? {
        AppResolve.pickNumber(text)?.let { return Route(listOf(ToolCall("open_app", mapOf("name" to it), Risk.REVERSIBLE))) }
        val t = text.lowercase()
        if (!devW.containsMatchIn(t) && lastTool != null && (onW.containsMatchIn(t) || offW.containsMatchIn(t))) {
            val on = onW.containsMatchIn(t) && !offW.containsMatchIn(t)
            val args = if (lastTool == "torch") mapOf("on" to if (on) "1" else "0") else mapOf("delta" to if (on) "15" else "-15")
            return Route(listOf(ToolCall(lastTool!!, args, Risk.REVERSIBLE)))
        }
        val list = Grammar.parse(text)
        if (list.isEmpty()) return null
        if (Grammar.isTie(list)) return Route(emptyList(), "কোনটা — ${list[0].action} নাকি ${list[1].action}?")
        val i = list.first()
        val tool = map[i.action] ?: return null
        lastTool = tool
        val risk = when (i.action) {
            "battery", "storage", "ram", "temp", "network", "note_read", "file_list", "file_find", "app_list", "selfcheck", "app_index" -> Risk.READ
            "close", "remind_in" -> Risk.CONFIRM
            else -> Risk.REVERSIBLE
        }
        return Route(listOf(ToolCall(tool, i.slots, risk)))
    }
}
