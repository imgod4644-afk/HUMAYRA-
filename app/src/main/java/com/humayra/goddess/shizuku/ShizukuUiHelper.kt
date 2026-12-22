package com.humayra.goddess.shizuku

import android.content.Context
import com.humayra.goddess.security.CyberShield
import com.humayra.goddess.storage.AppConfig
import kotlinx.coroutines.delay
import java.util.regex.Pattern

object ShizukuUiHelper {
    private suspend fun safeDump(ctx: Context): Result<String> {
        val xml = ShizukuBridge.runShell(ctx, "uiautomator dump /data/local/tmp/h_ui.xml && cat /data/local/tmp/h_ui.xml").getOrElse { return Result.failure(it) }
        val pkg = Regex("package=\"([^\"]+)\"").find(xml)?.groupValues?.getOrNull(1).orEmpty()
        val txt = Regex("(?:text|content-desc)=\"([^\"]{1,60})\"").findAll(xml).map { it.groupValues[1] }.take(25).joinToString(" ")
        if (CyberShield.isSensitiveScreen(pkg, txt, AppConfig(ctx).blacklistSet())) return Result.failure(SecurityException("🛡️ Sensitive screen protected"))
        return Result.success(xml)
    }
    suspend fun readScreen(ctx: Context): String {
        val xml = safeDump(ctx).getOrElse { return "❌ ${it.message}" }
        val pkg = Regex("package=\"([^\"]+)\"").find(xml)?.groupValues?.getOrNull(1).orEmpty()
        val items = Regex("(?:text|content-desc)=\"([^\"]{1,45})\"").findAll(xml).map { it.groupValues[1].trim() }.filter { it.isNotEmpty() }.distinct().take(24).joinToString(" | ")
        return "Screen[$pkg]: $items"
    }
    suspend fun tapByText(ctx: Context, targets: List<String>, waitMs: Long = 900L): Result<String> {
        if (waitMs > 0) delay(waitMs)
        val xml = safeDump(ctx).getOrElse { return Result.failure(it) }
        val nodes = xml.split("<node ")
        for (t in targets) {
            val hit = nodes.firstOrNull { n -> n.contains("text=\"$t", true) || n.contains("content-desc=\"$t", true) } ?: continue
            val m = Pattern.compile("bounds=\"\\[(\\d+),(\\d+)]\\[(\\d+),(\\d+)]\"").matcher(hit)
            if (m.find()) {
                val cx = (m.group(1)!!.toInt() + m.group(3)!!.toInt()) / 2; val cy = (m.group(2)!!.toInt() + m.group(4)!!.toInt()) / 2
                ShizukuBridge.injectTap(ctx, cx, cy); return Result.success("✅ Tapped '$t' ($cx,$cy)")
            }
        }
        return Result.failure(IllegalStateException("Button not visible"))
    }
    suspend fun scroll(ctx: Context, dir: String): String {
        val dm = ctx.resources.displayMetrics; val x = dm.widthPixels / 2
        val d = dir.equals("down", true); val y1 = (dm.heightPixels * if (d) 0.72f else 0.28f).toInt(); val y2 = (dm.heightPixels * if (d) 0.28f else 0.72f).toInt()
        return ShizukuBridge.runShell(ctx, "input swipe $x $y1 $x $y2 260").fold({ "✅ Scrolled $dir" }, { "❌ ${it.message}" })
    }
}
