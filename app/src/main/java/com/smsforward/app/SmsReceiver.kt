package com.smsforward.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony

class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        // Diagnostic: receiver fire হয়েছে কিনা — সাথে সাথেই log!
        LogStore.add(context, "SYSTEM", "SMS_RECEIVED fired", "SUCCESS", 0)

        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isEmpty()) return

        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        val phone = prefs.getString("phone", "") ?: ""
        val fullSms = messages.joinToString(" ") { it.displayMessageBody }

        Forwarder.forward(context, phone, fullSms)
    }
}
