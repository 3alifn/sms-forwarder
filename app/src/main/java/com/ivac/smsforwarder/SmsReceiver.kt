package com.ivac.smsforwarder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

class SmsReceiver : BroadcastReceiver() {

    private val WEBHOOK_URL = "https://otp.3tunnel.stream/sms"

    // false = টেস্ট মোড (যেকোনো SMS forward)
    // true  = production (শুধু IVAC_BD SMS forward)
    private val filterIvacOnly = false

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isEmpty()) return

        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        val phone = prefs.getString("phone", "") ?: ""

        val fullSms = messages.joinToString(" ") { it.displayMessageBody }

        if (filterIvacOnly && !fullSms.contains("IVACBD", ignoreCase = true)) return

        val body = "ACCT:$phone | $fullSms"

        thread {
            val result = postToWebhook(WEBHOOK_URL, body)
            val status = if (result in 200..299) "SUCCESS" else "FAILED"
            LogStore.add(context, phone, fullSms, status, result)
        }
    }

    private fun postToWebhook(webhook: String, body: String): Int {
        return try {
            val url = URL(webhook)
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.connectTimeout = 15000
            conn.readTimeout = 15000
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
