package com.humayra.goddess.actions

import android.Manifest
import android.content.*
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.content.ContextCompat
import com.humayra.goddess.shizuku.ShizukuBridge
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
}
