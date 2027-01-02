package com.humayra.goddess.core

import android.content.Context
import android.content.pm.ApplicationInfo

/** ফোনের সব প্যাকেজ — সিস্টেম, বন্ধ, চালুযোগ্য — সব এক জায়গায়। */
object AppIndex {
    data class App(val pkg: String, val label: String, val system: Boolean, val enabled: Boolean, val launchable: Boolean)

    fun all(ctx: Context): List<App> {
        val pm = ctx.packageManager
        return pm.getInstalledApplications(0).map { ai ->
            App(ai.packageName, pm.getApplicationLabel(ai).toString(),
                (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0, ai.enabled,
                pm.getLaunchIntentForPackage(ai.packageName) != null)
        }.sortedBy { it.label.lowercase() }
    }

    fun stats(ctx: Context): String {
        val a = all(ctx)
        return "📦 মোট ${a.size} • সিস্টেম ${a.count { it.system }} • বন্ধ ${a.count { !it.enabled }} • চালুযোগ্য ${a.count { it.launchable }}"
    }

    fun find(ctx: Context, q: String) = all(ctx).filter { it.label.contains(q, true) || it.pkg.contains(q, true) }.take(15)
}
