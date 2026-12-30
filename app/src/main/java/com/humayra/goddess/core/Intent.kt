package com.humayra.goddess.core

/** গ্রামার যা ফেরায়। confidence ৯০ = ক্যাটাগরি+স্লট, ৭০ = শুধু ক্যাটাগরি। */
data class Intent(
    val category: String,
    val action: String,
    val slots: Map<String, String>,
    val raw: String,
    val confidence: Int
) {
    fun slot(k: String, d: String = "") = slots[k] ?: d
    fun risk(): Risk = when (category) {
        "READ" -> Risk.READ
        "CONFIRM" -> Risk.CONFIRM
        "DOUBLE" -> Risk.DOUBLE
        else -> Risk.REVERSIBLE
    }
}
