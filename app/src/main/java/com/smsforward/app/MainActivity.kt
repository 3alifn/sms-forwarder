package com.smsforward.app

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
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {

    private lateinit var phoneInput: EditText
    private lateinit var phoneValidation: TextView
    private lateinit var otpInput: EditText
    private lateinit var manualOtpSection: LinearLayout
    private lateinit var modeGroup: RadioGroup
    private lateinit var statusText: TextView
    private lateinit var dotText: TextView
    private lateinit var saveButton: Button
    private lateinit var changeButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        phoneInput = findViewById(R.id.phone_input)
        phoneValidation = findViewById(R.id.phone_validation)
        otpInput = findViewById(R.id.otp_input)
        manualOtpSection = findViewById(R.id.manual_otp_section)
        modeGroup = findViewById(R.id.mode_group)
        statusText = findViewById(R.id.status_text)
        dotText = findViewById(R.id.dot_text)
        saveButton = findViewById(R.id.save_button)
        changeButton = findViewById(R.id.change_button)
        val permissionStatus = findViewById<TextView>(R.id.permission_status)
        val otpSubmitButton = findViewById<Button>(R.id.otp_submit_button)
        val logButton = findViewById<Button>(R.id.log_button)
        val webhookCheckButton = findViewById<Button>(R.id.webhook_check_button)
        val batteryButton = findViewById<Button>(R.id.battery_button)

        requestPermissions()

        // SMS permission status (স্পষ্ট green/red)
        val smsGranted = ContextCompat.checkSelfPermission(
            this, Manifest.permission.RECEIVE_SMS
        ) == PackageManager.PERMISSION_GRANTED
        if (smsGranted) {
            permissionStatus.text = "✓ SMS permission: Granted"
            permissionStatus.setTextColor(Color.GREEN)
        } else {
            permissionStatus.text = "✗ SMS permission: NOT granted! Settings → Apps → SMS Forwarder → Permissions → SMS → Allow"
            permissionStatus.setTextColor(Color.RED)
        }

        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        val savedPhone = prefs.getString("phone", "") ?: ""

        if (savedPhone.isNotEmpty()) {
            phoneInput.setText(savedPhone)
            setPhoneReadOnly()
            phoneValidation.text = "✓ Valid"
            phoneValidation.setTextColor(Color.GREEN)
        } else {
            phoneInput.isEnabled = true
            changeButton.visibility = View.GONE
        }

        // Mode: auto (default) / manual
        val mode = prefs.getString("mode", "auto")
        if (mode == "manual") {
            modeGroup.check(R.id.manual_radio)
            manualOtpSection.visibility = View.VISIBLE
        } else {
            modeGroup.check(R.id.auto_radio)
            manualOtpSection.visibility = View.GONE
        }

        modeGroup.setOnCheckedChangeListener { _, checkedId ->
            if (checkedId == R.id.manual_radio) {
                prefs.edit().putString("mode", "manual").apply()
                manualOtpSection.visibility = View.VISIBLE
            } else {
                prefs.edit().putString("mode", "auto").apply()
                manualOtpSection.visibility = View.GONE
            }
        }

        saveButton.setOnClickListener {
            val phone = phoneInput.text.toString().trim()
            if (phone.isEmpty()) {
                phoneValidation.text = "✗ Phone number লিখুন"
                phoneValidation.setTextColor(Color.RED)
                return@setOnClickListener
            }
            if (!phone.matches(Regex("^01[2-9]\\d{8}$"))) {
                phoneValidation.text = "✗ ভুল নম্বর! ১১ digit বাংলাদেশি নম্বর (01XXXXXXXXX)"
                phoneValidation.setTextColor(Color.RED)
                return@setOnClickListener
            }
            phoneValidation.text = "✓ Valid"
            phoneValidation.setTextColor(Color.GREEN)
            prefs.edit().putString("phone", phone).apply()
            setPhoneReadOnly()
            startForwardService()
            Toast.makeText(this, "Saved!", Toast.LENGTH_SHORT).show()
        }

        changeButton.setOnClickListener {
            phoneInput.isEnabled = true
            phoneInput.requestFocus()
            saveButton.visibility = View.VISIBLE
            changeButton.visibility = View.GONE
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

        startForwardService()
        checkWebhook()
    }

    private fun setPhoneReadOnly() {
        phoneInput.isEnabled = false
        saveButton.visibility = View.GONE
        changeButton.visibility = View.VISIBLE
        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        val phone = prefs.getString("phone", "") ?: ""
        statusText.text = "Phone: $phone"
    }

    private fun checkSmsPermissionStatus(): String {
        val granted = ContextCompat.checkSelfPermission(
            this, Manifest.permission.RECEIVE_SMS
        ) == PackageManager.PERMISSION_GRANTED
        return if (granted) "✓ SMS permission: Granted" else "✗ SMS permission: NOT granted!"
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
        if (!otp.matches(Regex("^\\d{6}$"))) {
            Toast.makeText(this, "✗ ৬ digit OTP লিখুন", Toast.LENGTH_LONG).show()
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
                    Toast.makeText(this, "✅ OTP sent ✓", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "❌ OTP send failed", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun checkWebhook() {
        dotText.text = "●"
        dotText.setTextColor(Color.GRAY)
        statusText.text = "Webhook: checking..."
        thread {
            val code = Forwarder.healthCheck()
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
