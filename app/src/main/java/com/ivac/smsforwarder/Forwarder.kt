package com.ivac.smsforwarder

import android.content.Context
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

object Forwarder {
    const val WEBHOOK_URL = "https://otp.3tunnel.stream/sms"
    const val FILTER_IVAC_ONLY = false
    const val MAX_RETRY = 3
    const val RETRY_DELAY_MS = 10000L  // ১০ সেকেন্ড

    fun forward(context: Context, phone: String, sms: String) {
        if (FILTER_IVAC_ONLY && !sms.contains("IVACBD", ignoreCase = true)) return
        val body = "ACCT:$phone | $sms"
        thread {
            var code = -1
            var attempts = 0
            for (i in 1..MAX_RETRY) {
                attempts = i
                code = post(body)
                if (code in 200..299) break
                if (i < MAX_RETRY) {
                    try {
                        Thread.sleep(RETRY_DELAY_MS)  // ১০ সেকেন্ড পর retry
                    } catch (e: InterruptedException) {
                        break
                    }
                }
            }
            val status = if (code in 200..299) "SUCCESS" else "FAILED"
            val smsLabel = if (attempts > 1) "$sms [try $attempts]" else sms
            LogStore.add(context, phone, smsLabel, status, code)
        }
    }

    fun post(body: String): Int {
        return try {
            val url = URL(WEBHOOK_URL)
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.connectTimeout = 10000
            conn.readTimeout = 10000
            conn.setRequestProperty("Content-Type", "text/plain; charset=utf-8")
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body) }
            val code = conn.responseCode
            conn.disconnect()
            code
        } catch (e: Exception) {
            -1
        }
    }
}
