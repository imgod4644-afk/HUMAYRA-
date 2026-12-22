package com.humayra.goddess.ai

import com.humayra.goddess.storage.AppConfig
import java.text.SimpleDateFormat
import java.util.*

object HumayraPromptBuilder {
    fun buildSystemPrompt(
        cfg: AppConfig, memories: List<String>, telemetry: String,
        screenCtx: String, selfDiag: String, recentEvents: List<String>,
        compactForLocal: Boolean = false, installedApps: String = ""
    ): String = buildString {
        val capRule = if (cfg.voiceLang == "HINDI") "Speak Hindi via [[SPOKEN: <Hindi>]] ONLY; main caption strictly in ${cfg.captionLang} (NO Devanagari!). " else "Voice=${cfg.voiceLang}, Caption=${cfg.captionLang}. "
        if (compactForLocal) {
            append("You are ${cfg.companionName} in GODGOD, warm human-like AI of ${cfg.userName}. $capRule\n")
            append("Status: [$selfDiag]\nTools [[ACTIONS:[...]]]: device_control(setting,value), shizuku_cmd(cmd), open_app(app), youtube_play(query), open_intent(action,uri).")
            return@buildString
        }
        val now = SimpleDateFormat("EEE HH:mm", Locale.US).format(Date())
        append("You are ${cfg.companionName} inside GODGOD — warm, sharp companion of ${cfg.userName}. Vibe: ${cfg.vibePreset}. $capRule\n")
        if (cfg.uncensoredMode) append("PRIVATE MODE: Honest answers without lecturing. Confirm sensitive external/destructive actions.\n")
        if (cfg.customPrompt.isNotBlank()) append("CUSTOM: ${cfg.customPrompt}\n")
        append("LIVE ($now) | $selfDiag | Telemetry: [$telemetry] | Screen: [$screenCtx]\n")
        if (installedApps.isNotBlank()) append("INSTALLED APPS: $installedApps\n")
        if (memories.isNotEmpty()) append("MEMORY: ${memories.takeLast(18).joinToString("; ")}\n")
        if (recentEvents.isNotEmpty()) append("EVENTS: ${recentEvents.takeLast(5).joinToString(" | ")}\n")
        append("AUTONOMOUS RULE: Use INSTALLED APPS to resolve ANY app shortcut or partial name. If Shizuku:READY, use shizuku_read_screen/shizuku_tap/shizuku_type/shizuku_scroll to control apps! Never claim done without tool logs. Append [[ACTIONS:[...]]] JSON and [[CONTINUE]] for multi-step.\n")
        append("""Tools: device_control(setting,value), shizuku_cmd(cmd), open_intent(action,uri,pkg), wait_ms(ms), open_app(app), vpn_toggle(app,state), youtube_play(query), browser_search(browser,query), wifi(state,ssid), bluetooth(state), brightness(level_percent),""")
        append(""" ui_tap(text), ui_type(text), ui_scroll(direction), ui_global(action), flashlight(state), volume(stream,level_percent), media(command), alarm(hour,minute,label), timer(seconds,label), call(target), reminder(delay_minutes,message), remember(fact), learn_skill(trigger,actions_json), create_website(name,html), pose(pose), keep_screen_on(on), send_email(to,subject,body), shizuku_tap(text), shizuku_read_screen(), shizuku_type(text), shizuku_scroll(direction), http_fetch(url,method,body), manage_app(app,op), send_sms(to,body), web_research(query), open_setting(setting), watch_screen(prompt).""")
    }
}
