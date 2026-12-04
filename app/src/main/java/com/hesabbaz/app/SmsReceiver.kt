package com.hesabbaz.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

class SmsReceiver : BroadcastReceiver() {

    companion object {
        private const val WEBHOOK_URL = "https://script.google.com/macros/s/AKfycbwv2FaHQGae7jd_R8mETN3EaHtcjzp7rBe1epAB6AjlDiyfHASbsjj4rjfxt2nCE3k/exec"
        private const val SECRET_KEY = "DDontspyy@11"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        val groupedBySender = mutableMapOf<String, StringBuilder>()

        for (msg in messages) {
            val sender = msg.originatingAddress ?: "Unknown"
            val body = msg.messageBody ?: ""
            groupedBySender.getOrPut(sender) { StringBuilder() }.append(body)
        }

        val bankMessages = groupedBySender.filter { looksLikeBankSms(it.value.toString().trim()) }
        if (bankMessages.isEmpty()) return

        // نگه داشتن فرآیند زنده تا اتمام ارسال شبکه
        val pendingResult = goAsync()
        Thread {
            try {
                for ((sender, sb) in bankMessages) {
                    sendSmsToSheet(sender, sb.toString().trim())
                }
            } finally {
                pendingResult.finish()
            }
        }.start()
    }

    private fun looksLikeBankSms(text: String): Boolean {
        val keywords = listOf("واریز", "برداشت", "مانده", "موجودی", "خرید", "کارت", "شبا", "حساب", "ریال", "تومان")
        return keywords.any { text.contains(it) }
    }

    private fun sendSmsToSheet(sender: String, body: String) {
        try {
            val payload = JSONObject().apply {
                put("secret", SECRET_KEY)
                put("sender", sender)
                put("body", body)
            }.toString()

            val url = URL(WEBHOOK_URL)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                instanceFollowRedirects = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                connectTimeout = 20000
                readTimeout = 20000
            }

            OutputStreamWriter(conn.outputStream, "UTF-8").use { writer ->
                writer.write(payload)
                writer.flush()
            }

            conn.responseCode
            conn.disconnect()
        } catch (_: Exception) {
        }
    }
}
