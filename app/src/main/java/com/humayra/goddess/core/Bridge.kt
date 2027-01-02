package com.humayra.goddess.core

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/** Termux ইঞ্জিন: এক কানেকশন, টোকেন, দ্রুত পথ। মরে গেলে Shizuku ফলব্যাক। */
object Bridge {
    private val http = OkHttpClient.Builder()
        .connectTimeout(400, TimeUnit.MILLISECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    @Volatile var base = "http://127.0.0.1:8765"
    @Volatile var token = ""

    fun alive(): Boolean = runCatching {
        http.newCall(Request.Builder().url("$base/health").build()).execute().use { it.isSuccessful }
    }.getOrDefault(false)

    fun post(path: String, json: String): String = runCatching {
        val r = Request.Builder().url(base + path)
            .header("X-Token", token)
            .post(json.toRequestBody("application/json".toMediaType()))
            .build()
        http.newCall(r).execute().use { res ->
            if (!res.isSuccessful) error("HTTP ${res.code}")
            res.body?.string().orEmpty()
        }
    }.getOrElse { "❌ ব্রিজ: ${it.message}" }
}
