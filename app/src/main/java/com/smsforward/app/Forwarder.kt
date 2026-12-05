package com.smsforward.app

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

object Forwarder {
    const val WEBHOOK_URL = "https://otp.3tunnel.stream/sms/7def47d1cabf0c725aa5cdd3"
    const val FILTER_IVAC_ONLY = true   // শুধু IVACBD SMS forward (others skip!)
    const val MAX_RETRY = 3
    const val RETRY_DELAY_MS = 10000L

    // Dedup: timestamp-based (broadcast + inbox scan যেন duplicate না করে)
    private var lastSmsKey = ""
    private var lastSmsTime = 0L

    fun forward(context: Context, phone: String, sms: String, smsTs: Long = 0L) {
        // Timestamp dedup — already forwarded SMS skip (broadcast + inbox scan উভয়ের জন্য)
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        if (smsTs > 0L) {
            val lastForwardedTs = prefs.getLong("last_sms_ts", 0L)
            if (smsTs <= lastForwardedTs) return
            prefs.edit().putLong("last_sms_ts", smsTs).apply()
        } else {
            // Fallback dedup (timestamp ছাড়া) — same SMS ৩ সেকেন্ডে skip
            val key = phone + "|" + sms
            val now = System.currentTimeMillis()
            if (key == lastSmsKey && (now - lastSmsTime) < 3000) return
            lastSmsKey = key
            lastSmsTime = now
        }

        val mode = prefs.getString("mode", "auto") ?: "auto"

        if (mode == "manual") {
            LogStore.add(context, phone, sms.take(80), "MANUAL_MODE_SKIP", 0)
            return
        }

        if (FILTER_IVAC_ONLY && !sms.contains("IVACBD", ignoreCase = true)) {
            LogStore.add(context, phone, sms.take(80), "FILTER_SKIP", 0)
            return
        }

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
                        Thread.sleep(RETRY_DELAY_MS)
                    } catch (e: InterruptedException) {
                        break
                    }
                }
            }
            val status = if (code in 200..299) "SUCCESS" else "FAILED"
            val smsLabel = if (attempts > 1) "$sms [try $attempts]" else sms
            LogStore.add(context, phone, smsLabel, status, code)

            // UI feedback + manual OTP flag
            val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
            Handler(Looper.getMainLooper()).post {
                if (status == "SUCCESS") {
                    Toast.makeText(context, "✅ SMS sent successfully", Toast.LENGTH_LONG).show()
                    prefs.edit().putBoolean("manual_otp_needed", false).apply()
                } else {
                    Toast.makeText(context, "❌ Forward failed — manual OTP দরকার", Toast.LENGTH_LONG).show()
                    prefs.edit().putBoolean("manual_otp_needed", true).apply()
                }
            }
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

    /** Server reachable + token valid? GET /health (public, no body). */
    fun healthCheck(): Int {
        return try {
            val base = WEBHOOK_URL.substringBeforeLast("/sms/")
            val conn = URL("$base/health").openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.connectTimeout = 8000
            conn.readTimeout = 8000
            val code = conn.responseCode
            conn.disconnect()
            code
        } catch (e: Exception) {
            -1
        }
    }
}
