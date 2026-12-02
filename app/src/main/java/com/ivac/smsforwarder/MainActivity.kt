package com.ivac.smsforwarder

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {

    private val WEBHOOK_URL = "https://otp.3tunnel.stream/sms"

    private lateinit var phoneInput: EditText
    private lateinit var statusText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        phoneInput = findViewById(R.id.phone_input)
        statusText = findViewById(R.id.status_text)
        val saveButton = findViewById<Button>(R.id.save_button)
        val logButton = findViewById<Button>(R.id.log_button)

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECEIVE_SMS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS),
                100
            )
        }

        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        phoneInput.setText(prefs.getString("phone", "") ?: "")

        saveButton.setOnClickListener {
            val phone = phoneInput.text.toString().trim()
            if (phone.isEmpty()) {
                Toast.makeText(this, "Phone number লিখুন", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            prefs.edit().putString("phone", phone).apply()
            updateStatus()
            Toast.makeText(this, "Saved!", Toast.LENGTH_SHORT).show()
        }

        logButton.setOnClickListener {
            startActivity(Intent(this, LogActivity::class.java))
        }

        updateStatus()
    }

    private fun updateStatus() {
        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        val phone = prefs.getString("phone", "") ?: ""

        val phoneStatus = if (phone.isNotEmpty()) "✓ Phone: $phone" else "✗ Phone: সেভ হয়নি"
        statusText.text = "App: alive ✓\n$phoneStatus\nWebhook: checking..."

        thread {
            val code = testWebhook()
            val webhookStatus = if (code in 200..299) "✓ Webhook: connected" else "✗ Webhook: failed ($code)"
            runOnUiThread {
                statusText.text = "App: alive ✓\n$phoneStatus\n$webhookStatus"
            }
        }
    }

    private fun testWebhook(): Int {
        return try {
            val url = URL(WEBHOOK_URL)
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.connectTimeout = 10000
            conn.readTimeout = 10000
            conn.setRequestProperty("Content-Type", "text/plain; charset=utf-8")
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write("PING") }
            val code = conn.responseCode
            conn.disconnect()
            code
        } catch (e: Exception) {
            -1
        }
    }
}
