package com.ivac.smsforwarder

import android.os.Bundle
import android.text.Html
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class LogActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_log)

        val logText = findViewById<TextView>(R.id.log_text)
        val entries = LogStore.getAll(this)

        if (entries.isEmpty()) {
            logText.text = "কোনো log নাই এখনো।\nSMS এলে এখানে history দেখা যাবে।"
            return
        }

        val sdf = SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault())
        val sb = StringBuilder()
        for (e in entries) {
            val time = sdf.format(Date(e.ts))
            val dot = if (e.status == "SUCCESS")
                "<font color='#00C853'>●</font>" else "<font color='#FF1744'>●</font>"
            sb.append("[$time] $dot ${e.status}\n")
            sb.append("  Phone: ${e.phone}\n")
            sb.append("  SMS: ${e.sms}\n")
            if (e.status != "SUCCESS" && e.code != 0) {
                sb.append("  Code: ${e.code}\n")
            }
            sb.append("──────────────\n")
        }
        logText.text = Html.fromHtml(sb.toString(), Html.FROM_HTML_MODE_LEGACY)
    }
}
