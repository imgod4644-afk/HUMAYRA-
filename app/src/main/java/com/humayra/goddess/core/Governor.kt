package com.humayra.goddess.core

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager

/** ব্যাটারি ও তাপ দেখে ঠিক করে কতটা ভারী কাজ চলতে পারবে। */
object Governor {
    enum class Mode { FULL, LIGHT, OFFLINE }

    @Volatile private var tempC = 0f
    @Volatile private var battery = 100
    @Volatile private var charging = false

    fun sample(ctx: Context) {
        val bm = ctx.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        battery = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        val i = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        charging = i?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ==
            BatteryManager.BATTERY_STATUS_CHARGING
        tempC = (i?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
    }

    fun mode(): Mode = when {
        tempC >= 43f -> Mode.OFFLINE
        tempC >= 40f || (battery <= 20 && !charging) -> Mode.LIGHT
        else -> Mode.FULL
    }

    fun maxTokens(): Int = when (mode()) {
        Mode.FULL -> 700
        Mode.LIGHT -> 320
        Mode.OFFLINE -> 220
    }

    fun allowLocalModel() = mode() == Mode.FULL
}
