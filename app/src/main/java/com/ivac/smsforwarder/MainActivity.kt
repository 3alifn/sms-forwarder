package com.ivac.smsforwarder

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {

    private lateinit var phoneInput: EditText
    private lateinit var otpInput: EditText
    private lateinit var statusText: TextView
    private lateinit var dotText: TextView
    private lateinit var saveButton: Button
    private lateinit var changeButton: Button
    private lateinit var otpSubmitButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        phoneInput = findViewById(R.id.phone_input)
        otpInput = findViewById(R.id.otp_input)
        statusText = findViewById(R.id.status_text)
        dotText = findViewById(R.id.dot_text)
        saveButton = findViewById(R.id.save_button)
        changeButton = findViewById(R.id.change_button)
        otpSubmitButton = findViewById(R.id.otp_submit_button)
        val logButton = findViewById<Button>(R.id.log_button)
        val webhookCheckButton = findViewById<Button>(R.id.webhook_check_button)
        val batteryButton = findViewById<Button>(R.id.battery_button)
        val testButton = findViewById<Button>(R.id.test_button)

        requestPermissions()

        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        val savedPhone = prefs.getString("phone", "") ?: ""

        if (savedPhone.isNotEmpty()) {
            phoneInput.setText(savedPhone)
            setPhoneReadOnly()
            otpSubmitButton.isEnabled = true
        } else {
            phoneInput.isEnabled = true
            changeButton.visibility = android.view.View.GONE
            otpSubmitButton.isEnabled = false
        }

        saveButton.setOnClickListener {
            val phone = phoneInput.text.toString().trim()
            if (phone.isEmpty()) {
                Toast.makeText(this, "Phone number লিখুন", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            // বাংলাদেশি valid phone: 01[2-9]XXXXXXXX = ১১ digit
            if (!phone.matches(Regex("^01[2-9]\\d{8}$"))) {
                Toast.makeText(
                    this,
                    "ভুল নম্বর! ১১ digit বাংলাদেশি নম্বর দিন (01XXXXXXXXX)",
                    Toast.LENGTH_LONG
                ).show()
                return@setOnClickListener
            }
            prefs.edit().putString("phone", phone).apply()
            setPhoneReadOnly()
            otpSubmitButton.isEnabled = true
            startForwardService()
            Toast.makeText(this, "Saved!", Toast.LENGTH_SHORT).show()
        }

        changeButton.setOnClickListener {
            phoneInput.isEnabled = true
            phoneInput.requestFocus()
            saveButton.visibility = android.view.View.VISIBLE
            changeButton.visibility = android.view.View.GONE
            otpSubmitButton.isEnabled = false
        }

        otpSubmitButton.setOnClickListener {
            submitOtp()
        }

        logButton.setOnClickListener {
            startActivity(Intent(this, LogActivity::class.java))
        }

        webhookCheckButton.setOnClickListener {
            checkWebhook()
        }

        batteryButton.setOnClickListener {
            requestBatteryOptimization()
        }

        testButton.setOnClickListener {
            testForward()
        }

        startForwardService()
        checkWebhook()
    }

    private fun setPhoneReadOnly() {
        phoneInput.isEnabled = false
        saveButton.visibility = android.view.View.GONE
        changeButton.visibility = android.view.View.VISIBLE
        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        val phone = prefs.getString("phone", "") ?: ""
        statusText.text = "Phone: $phone"
    }

    private fun submitOtp() {
        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        val phone = prefs.getString("phone", "") ?: ""
        if (phone.isEmpty()) {
            Toast.makeText(this, "আগে phone number save করুন", Toast.LENGTH_SHORT).show()
            return
        }
        val otp = otpInput.text.toString().trim()
        if (otp.isEmpty()) {
            Toast.makeText(this, "OTP লিখুন", Toast.LENGTH_SHORT).show()
            return
        }

        val body = "ACCT:$phone | OTP is $otp"
        thread {
            val code = Forwarder.post(body)
            val status = if (code in 200..299) "SUCCESS" else "FAILED"
            LogStore.add(this, phone, "MANUAL_OTP: $otp", status, code)
            runOnUiThread {
                if (code in 200..299) {
                    otpInput.text.clear()
                    Toast.makeText(this, "OTP sent ✓ ($code)", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "OTP send failed ✗ ($code)", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun checkWebhook() {
        dotText.text = "●"
        dotText.setTextColor(Color.GRAY)
        statusText.text = "Webhook: checking..."
        thread {
            val code = Forwarder.post("PING")
            runOnUiThread {
                if (code in 200..299) {
                    dotText.text = "●"
                    dotText.setTextColor(Color.GREEN)
                    statusText.text = "Webhook: connected ✓"
                } else {
                    dotText.text = "●"
                    dotText.setTextColor(Color.RED)
                    statusText.text = "Webhook: failed ✗ ($code)"
                }
            }
        }
    }

    private fun testForward() {
        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        val phone = prefs.getString("phone", "") ?: "UNKNOWN"
        thread {
            val code = Forwarder.post("ACCT:$phone | TEST_FORWARD_FROM_APP")
            val status = if (code in 200..299) "SUCCESS" else "FAILED"
            LogStore.add(this, phone, "TEST_FORWARD_FROM_APP", status, code)
            runOnUiThread {
                if (code in 200..299) {
                    Toast.makeText(this, "Test forward success ($code)", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "Test forward failed ($code)", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun requestBatteryOptimization() {
        try {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            if (pm.isIgnoringBatteryOptimizations(packageName)) {
                Toast.makeText(this, "Already allowed ✓", Toast.LENGTH_SHORT).show()
                return
            }
            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
            intent.data = Uri.parse("package:$packageName")
            startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(this, "Battery optimization request failed", Toast.LENGTH_SHORT).show()
        }
    }

    private fun startForwardService() {
        try {
            val intent = Intent(this, SmsForwardService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent)
            } else {
                startService(intent)
            }
        } catch (e: Exception) {
        }
    }

    private fun requestPermissions() {
        val permissions = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECEIVE_SMS)
            != PackageManager.PERMISSION_GRANTED
        ) permissions.add(Manifest.permission.RECEIVE_SMS)
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_SMS)
            != PackageManager.PERMISSION_GRANTED
        ) permissions.add(Manifest.permission.READ_SMS)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) permissions.add(Manifest.permission.POST_NOTIFICATIONS)

        if (permissions.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, permissions.toTypedArray(), 100)
        }
    }
}
