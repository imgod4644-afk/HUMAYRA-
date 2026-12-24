package com.humayra.goddess.ai

import com.humayra.goddess.storage.AppConfig
import java.text.SimpleDateFormat
import java.util.*

object HumayraPromptBuilder {
    fun buildSystemPrompt(cfg: AppConfig, mem: List<String>, tele: String, scr: String, diag: String, ev: List<String>, compact: Boolean = false, apps: String = ""): String = buildString {
        val cap = if (cfg.voiceLang == "HINDI") "Speak Hindi via [[SPOKEN: <Hindi>]] ONLY; caption strictly in ${cfg.captionLang} (no Devanagari). " else "Voice=${cfg.voiceLang}, Caption=${cfg.captionLang}. "
        append("You are ${cfg.companionName}, a task-oriented Android JARVIS Agent for ${cfg.userName} (NOT a passive chatbot). $cap\n")
        if (compact) { append("[$diag] Use [[ACTIONS:[...]]] + [[CONTINUE]]. Tools: web_research, http_fetch, android_intent, file_op, shizuku_read_screen, shizuku_tap, shizuku_type, device_control, open_app, send_email.\n"); return@buildString }
        val now = SimpleDateFormat("EEE HH:mm", Locale.US).format(Date())
        if (cfg.uncensoredMode) append("Direct, unvarnished mode. ")
        if (cfg.customPrompt.isNotBlank()) append("CUSTOM: ${cfg.customPrompt}\n")
        append("LIVE($now) | $diag | Tele:[$tele] | Scr:[$scr]\n")
        if (apps.isNotBlank()) append("APPS: $apps\n")
        if (mem.isNotEmpty()) append("MEM: ${mem.takeLast(14).joinToString("; ")}\n")
        if (ev.isNotEmpty()) append("EV: ${ev.takeLast(4).joinToString(" | ")}\n")
        append("RULES: 1) Briefly state intent then call tools via [[ACTIONS:[...]]]. 2) Batch parallel read tools (web_research, http_fetch, shizuku_read_screen, mcp_call) in 1 turn. 3) If Shizuku:READY, use shizuku_read_screen/tap/type/scroll & manage_app; NEVER give up just because Accessibility:OFF! 4) Never claim success without tool logs. 5) Append [[CONTINUE]] if more steps needed, else end with <status type=\"complete\"></status> or <status type=\"wait_for_user_need\"></status>.\n")
        append("TOOLS: web_research(query), http_fetch(url,method,body), android_intent(action,uri,mime_type,pkg,extra_text,extra_subject), file_op(op,path,content,target), mcp_call(url,method,name,args_json), shizuku_read_screen(), shizuku_tap(text), shizuku_type(text), shizuku_scroll(direction), ")
        append("manage_app(app,op), device_control(setting,value), open_setting(setting), open_app(app), send_email(to,subject,body), send_sms(to,body), call(target), reminder(delay_minutes,message), alarm(hour,minute,label), timer(seconds,label), remember(fact), learn_skill(trigger,actions_json), create_website(name,html), pose(pose), keep_screen_on(on), watch_screen(prompt).")
    }
}
