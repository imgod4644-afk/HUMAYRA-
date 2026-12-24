package com.humayra.goddess.actions

import android.Manifest
import android.content.*
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.content.ContextCompat
import com.humayra.goddess.security.CyberShield
import com.humayra.goddess.service.HumayraAccessibilityService
import com.humayra.goddess.shizuku.*
import kotlinx.coroutines.*
object SafeActionGates {
    private val blocked = listOf("rm -rf", "mkfs", "dd if=", "reboot", "shutdown", "pm uninstall", "format ", ">/dev/")
    fun confirmShell(ctx: Context, rawCmd: String, cb: ActionCallbacks): String {
        val cmd = rawCmd.trim()
        if (cmd.isBlank()) return "❌ Empty shell command"
        if (!ShizukuBridge.hasPermission()) return "❌ Shizuku অফ।"
        if (blocked.any { cmd.contains(it, true) }) return "🛡️ Blocked unsafe shell command: $cmd"
        cb.onConfirmRequired("Run Shizuku shell: $cmd?") {
            CoroutineScope(Dispatchers.IO).launch { ShizukuBridge.runShell(ctx, cmd) }
        }
        return "⏳ Confirm shell command"
    }
    fun confirmForceStop(ctx: Context, target: String, cb: ActionCallbacks): String {
        if (!ShizukuBridge.hasPermission()) return DeviceSettingsRedirect.openExactSetting(ctx, "app_details")
        val pkg = FuzzyMatch.bestPackage(ctx, target) ?: target.trim()
        if (pkg.isBlank() || pkg.equals(ctx.packageName, true)) return "❌ Invalid force-stop target"
        cb.onConfirmRequired("Force-stop $pkg?") {
            CoroutineScope(Dispatchers.IO).launch { ShizukuBridge.forceStop(ctx, pkg) }
        }
        return "⏳ Confirm force-stop $pkg"
    }
    fun safeCall(ctx: Context, tg: String, num: String, cb: ActionCallbacks): String {
        if (num.isBlank() || num.length < 3) return "❌ Valid number বা contact পাওয়া যায়নি: $tg"
        cb.onConfirmRequired("কল করবেন: $tg ($num)?") {
            val ok = ContextCompat.checkSelfPermission(ctx, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
            ctx.startActivity(Intent(if (ok) Intent.ACTION_CALL else Intent.ACTION_DIAL, Uri.parse("tel:$num")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        return "⏳ Confirm call"
    }
    fun confirmShizukuTap(ctx: Context, target: String, cb: ActionCallbacks): String {
        if (!ShizukuBridge.hasPermission()) return "❌ Shizuku অফ।"
        if (CyberShield.isSensitiveScreen(HumayraAccessibilityService.activePackage, HumayraAccessibilityService.activeScreenText, emptySet())) return "🛡️ Blocked on sensitive screen"
        cb.onConfirmRequired("Shizuku দিয়ে '$target' চাপব?") { CoroutineScope(Dispatchers.IO).launch { ShizukuUiHelper.tapByText(ctx, listOf(target), 300L) } }
        return "⏳ Confirm Shizuku tap"
    }
    fun confirmShizukuType(ctx: Context, txt: String, cb: ActionCallbacks): String {
        if (!ShizukuBridge.hasPermission()) return "❌ Shizuku অফ।"
        cb.onConfirmRequired("Shizuku দিয়ে টাইপ করব: ${txt.take(30)}?") { CoroutineScope(Dispatchers.IO).launch { ShizukuBridge.injectText(ctx, txt) } }
        return "⏳ Confirm Shizuku type"
    }
    fun confirmEmailSend(ctx: Context, to: String, sub: String, body: String, cb: ActionCallbacks): String {
        val perm = com.humayra.goddess.security.ToolPermissionStore.get(ctx, "send_email")
        if (perm == com.humayra.goddess.security.ToolPerm.DENY) return "🛡️ send_email is DENY"
        val exec: () -> Unit = {
            WebResearchAndComms.sendEmail(ctx, to, sub, body)
            if (to.isNotBlank() && body.isNotBlank()) CoroutineScope(Dispatchers.IO).launch {
                delay(2200L); val acc = HumayraAccessibilityService.instance
                if (acc != null && com.humayra.goddess.storage.AppConfig(ctx).accessibilityOptIn) acc.waitAndTapAny(listOf("Send", "পাঠান"), 3500L)
                else if (ShizukuBridge.hasPermission()) ShizukuUiHelper.tapByText(ctx, listOf("Send", "পাঠান"), 400L)
            }
        }
        if (perm == com.humayra.goddess.security.ToolPerm.AUTO) { exec(); return "✉️ Sending email to $to" }
        cb.onConfirmRequired("Send email to ${to.ifBlank { "?" }}?\nSub: ${sub.take(30)}") { exec() }
        return "⏳ Confirm email send"
    }
}
