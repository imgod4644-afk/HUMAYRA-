package com.humayra.goddess.core

/** প্রতি কাজের সময় মাপে, যাতে গতি যাচাই করা যায়। */
object Latency {
    @Volatile var lastFastMs = 0L
    @Volatile var lastCloudMs = 0L
    inline fun <T> time(block: () -> T): Pair<T, Long> {
        val t0 = System.nanoTime()
        val r = block()
        return r to (System.nanoTime() - t0) / 1_000_000
    }
}
