package com.ivac.smsforwarder

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object LogStore {
    private const val PREFS = "logs"
    private const val KEY = "entries"
    private const val MAX = 100

    fun add(context: Context, phone: String, sms: String, status: String, code: Int) {
        try {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val arr = JSONArray(prefs.getString(KEY, "[]"))
            val obj = JSONObject()
            obj.put("ts", System.currentTimeMillis())
            obj.put("phone", phone)
            obj.put("sms", sms.take(80))
            obj.put("status", status)
            obj.put("code", code)
            arr.put(obj)
            while (arr.length() > MAX) arr.remove(0)
            prefs.edit().putString(KEY, arr.toString()).apply()
        } catch (e: Exception) {
        }
    }

    fun getAll(context: Context): List<LogEntry> {
        val list = mutableListOf<LogEntry>()
        try {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val arr = JSONArray(prefs.getString(KEY, "[]"))
            for (i in arr.length() - 1 downTo 0) {
                val obj = arr.getJSONObject(i)
                list.add(
                    LogEntry(
                        ts = obj.getLong("ts"),
                        phone = obj.optString("phone", ""),
                        sms = obj.optString("sms", ""),
                        status = obj.optString("status", ""),
                        code = obj.optInt("code", 0)
                    )
                )
            }
        } catch (e: Exception) {
        }
        return list
    }
}

data class LogEntry(
    val ts: Long,
    val phone: String,
    val sms: String,
    val status: String,
    val code: Int
)
