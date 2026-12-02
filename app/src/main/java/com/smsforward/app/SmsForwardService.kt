package com.smsforward.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import android.provider.Telephony
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

class SmsForwardService : Service() {

    private var smsReceiver: BroadcastReceiver? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(1, buildNotification())
        registerSmsReceiver()
        return START_STICKY
    }

    private fun registerSmsReceiver() {
        if (smsReceiver != null) return

        val hasSms = ContextCompat.checkSelfPermission(
            this, android.Manifest.permission.RECEIVE_SMS
        ) == PackageManager.PERMISSION_GRANTED
        LogStore.add(this, "SYSTEM", "SMS permission: $hasSms", "SUCCESS", 0)

        smsReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

                val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
                if (messages.isEmpty()) return

                val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
                val phone = prefs.getString("phone", "") ?: ""
                val fullSms = messages.joinToString(" ") { it.displayMessageBody }

                Forwarder.forward(context, phone, fullSms)
            }
        }

        val filter = IntentFilter(Telephony.Sms.Intents.SMS_RECEIVED_ACTION)
        filter.priority = 2147483647

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(smsReceiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            registerReceiver(smsReceiver, filter)
        }

        LogStore.add(this, "SYSTEM", "SMS receiver registered", "SUCCESS", 0)
    }

    override fun onDestroy() {
        try {
            smsReceiver?.let { unregisterReceiver(it) }
        } catch (e: Exception) {
        }
        smsReceiver = null
        super.onDestroy()
    }

    private fun buildNotification(): Notification {
        val channelId = "sms_forward"
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId, "SMS Forwarder", NotificationManager.IMPORTANCE_LOW
            )
            nm.createNotificationChannel(channel)
        }

        val openIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle("SMS Forwarder")
            .setContentText("Listening for SMS...")
            .setOngoing(true)
            .setContentIntent(openIntent)
            .build()
    }
}
