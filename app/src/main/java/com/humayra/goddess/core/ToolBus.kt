package com.humayra.goddess.core

import android.content.Context
import com.humayra.goddess.storage.AppConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext

data class ToolCall(val name: String, val args: Map<String, String>, val risk: Risk)

object ToolBus {
    private var log: AuditLog? = null

    suspend fun run(ctx: Context, plan: List<ToolCall>, cfg: AppConfig): List<String> =
        withContext(Dispatchers.Default) {
            plan.map { c ->
                async {
                    if (c.risk.needsConfirm) return@async "⚠️ " + c.name + ": কনফার্ম দরকার"
                    val (r, ms) = Latency.time { exec(ctx, c) }
                    runCatching {
                        (log ?: AuditLog(ctx).also { log = it }).write(c.name, c.args.toString(), c.risk, true, r)
                    }
                    r + " (" + ms + "ms)"
                }
            }.awaitAll()
        }

    private fun exec(ctx: Context, c: ToolCall): String = runCatching {
        when (c.name) {
            "torch" -> DeviceTools.torch(ctx, c.args["on"] == "1")
            "volume" -> c.args["pct"]?.let { DeviceTools.volume(ctx, it.toInt()) } ?: DeviceTools.volumeDelta(ctx, c.args["delta"]?.toInt() ?: 15)
            "brightness" -> c.args["pct"]?.let { DeviceTools.brightness(ctx, it.toInt()) } ?: DeviceTools.brightness(ctx, 60)
            "battery" -> DeviceTools.battery(ctx)
            "storage" -> DeviceTools.storage()
            "open_app" -> DeviceTools.openApp(ctx, c.args["name"].orEmpty())
            "image" -> MediaTools.image(ctx, c.args["prompt"].orEmpty())
            else -> "❓ অজানা টুল " + c.name
        }
    }.getOrElse { "❌ " + c.name + ": " + it.message }
}
