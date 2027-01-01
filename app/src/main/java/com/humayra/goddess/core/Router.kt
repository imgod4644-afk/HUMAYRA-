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
        "list" to "app_list", "back" to "back", "home" to "home", "recents" to "recents"
    )

    fun route(text: String): Route? {
        val list = Grammar.parse(text)
        if (list.isEmpty()) return null
        if (Grammar.isTie(list)) return Route(emptyList(), "কোনটা — ${list[0].action} নাকি ${list[1].action}?")
        val i = list.first()
        val tool = map[i.action] ?: return null
        val risk = when (i.action) {
            "battery", "storage", "ram", "temp", "network", "note_read", "file_list", "file_find", "app_list" -> Risk.READ
            "close", "remind_in" -> Risk.CONFIRM
            else -> Risk.REVERSIBLE
        }
        return Route(listOf(ToolCall(tool, i.slots, risk)))
    }
}
