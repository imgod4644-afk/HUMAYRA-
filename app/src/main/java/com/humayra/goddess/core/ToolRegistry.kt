package com.humayra.goddess.core

/** এক তালিকা, দুই স্তর। */
object ToolRegistry {

    data class Spec(val name: String, val bn: String, val en: String, val risk: Risk)

    val all: List<Spec> = listOf(
        Spec("torch", "টর্চ|ফ্ল্যাশ", "torch|flash", Risk.REVERSIBLE),
        Spec("volume", "ভলিউম|সাউন্ড", "volume|sound", Risk.REVERSIBLE),
        Spec("brightness", "উজ্জ্বল|ব্রাইটনেস", "brightness", Risk.REVERSIBLE),
        Spec("battery", "ব্যাটারি|চার্জ", "battery", Risk.READ),
        Spec("storage", "স্টোরেজ|জায়গা", "storage", Risk.READ),
        Spec("open_app", "খোল|ওপেন", "open|launch", Risk.REVERSIBLE),
        Spec("image", "ছবি বানা|ইমেজ|আঁক", "image|draw|generate", Risk.REVERSIBLE)
    )

    fun find(name: String): Spec? = all.firstOrNull { it.name == name }

    fun promptBlock(): String = all.joinToString("\n") { "- ${it.name} [${it.risk.name}]: ${it.bn} / ${it.en}" }
}
