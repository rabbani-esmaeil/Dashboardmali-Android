package com.esipay.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import org.json.JSONArray
import org.json.JSONObject

class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        val groupedBySender = mutableMapOf<String, StringBuilder>()

        for (msg in messages) {
            val sender = msg.originatingAddress ?: "Bank"
            val body = msg.messageBody ?: ""
            groupedBySender.getOrPut(sender) { StringBuilder() }.append(body)
        }

        val prefs = context.getSharedPreferences("hesabbaz_offline", Context.MODE_PRIVATE)
        val existingStr = prefs.getString("pending_sms", "[]") ?: "[]"
        val queue = try { JSONArray(existingStr) } catch (_: Exception) { JSONArray() }
        var added = false

        for ((sender, sb) in groupedBySender) {
            val fullText = sb.toString().trim()
            if (looksLikeBankSms(fullText)) {
                val item = JSONObject().apply {
                    put("sender", sender)
                    put("body", fullText)
                    put("time", System.currentTimeMillis())
                }
                queue.put(item)
                added = true
            }
        }

        if (added) {
            prefs.edit().putString("pending_sms", queue.toString()).apply()
        }
    }

    private fun looksLikeBankSms(text: String): Boolean {
        val keywords = listOf(
            "واریز", "برداشت", "مانده", "موجودی", "خرید", "کارت", "شبا", "حساب", "ریال", "تومان",
            "انتقال", "پایا", "ساتنا", "کارمزد", "تراکنش", "شارژ", "قبض", "درگاه", "پوز"
        )
        return keywords.any { text.contains(it) }
    }
}
