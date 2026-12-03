package com.smsforward.app

import android.Manifest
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
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.provider.Telephony
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

class SmsForwardService : Service() {

    private var smsReceiver: BroadcastReceiver? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private val handler = Handler(Looper.getMainLooper())
    private var syncRunning = false

    private val syncRunnable = object : Runnable {
        override fun run() {
            checkForNewSms()
            handler.postDelayed(this, 10000)  // প্রতি ১০ সেকেন্ড inbox scan
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(1, buildNotification())
        acquireWakeLock()
        registerSmsReceiver()
        startPeriodicSync()
        return START_STICKY
    }

    private fun acquireWakeLock() {
        try {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SmsForwarder::Sync")
            wakeLock?.acquire(10 * 60 * 1000L)
        } catch (e: Exception) {
        }
    }

    private fun registerSmsReceiver() {
        if (smsReceiver != null) return

        smsReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

                val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
                if (messages.isEmpty()) return

                val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
                val phone = prefs.getString("phone", "") ?: ""
                val fullSms = messages.joinToString(" ") { it.displayMessageBody }
                val ts = messages[0].timestampMillis

                Forwarder.forward(context, phone, fullSms, ts)
            }
        }

        val filter = IntentFilter(Telephony.Sms.Intents.SMS_RECEIVED_ACTION)
        filter.priority = 2147483647

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(smsReceiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            registerReceiver(smsReceiver, filter)
        }
    }

    private fun startPeriodicSync() {
        if (syncRunning) return
        syncRunning = true
        handler.post(syncRunnable)
    }

    private fun checkForNewSms() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_SMS)
            != PackageManager.PERMISSION_GRANTED) return

        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        val phone = prefs.getString("phone", "") ?: ""
        val lastTs = prefs.getLong("last_sms_ts", 0)
        val initTs = if (lastTs == 0L) System.currentTimeMillis() else lastTs

        try {
            val cursor = contentResolver.query(
                Uri.parse("content://sms/inbox"),
                arrayOf("address", "body", "date"),
                "date > ?",
                arrayOf(initTs.toString()),
                "date ASC LIMIT 100"  // পুরনো আগে — সব missed SMS ধরে!
            )

            var newestTs = initTs
            cursor?.use {
                val dateIdx = it.getColumnIndexOrThrow("date")
                val bodyIdx = it.getColumnIndexOrThrow("body")
                while (it.moveToNext()) {
                    val body = it.getString(bodyIdx) ?: ""
                    val ts = it.getLong(dateIdx)
                    if (ts > newestTs) newestTs = ts
                    Forwarder.forward(this, phone, body, ts)
                }
            }
            prefs.edit().putLong("last_sms_ts", newestTs).apply()
        } catch (e: Exception) {
        }
    }

    override fun onDestroy() {
        try {
            handler.removeCallbacks(syncRunnable)
            smsReceiver?.let { unregisterReceiver(it) }
            wakeLock?.let { if (it.isHeld) it.release() }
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
