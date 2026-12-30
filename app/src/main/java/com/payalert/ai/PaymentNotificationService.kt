package com.payalert.ai

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Handler
import android.os.Looper
import android.app.Notification
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PaymentNotificationService : NotificationListenerService() {

    private val supportedApps = mapOf(
        "com.google.android.apps.nbu.paisa.user" to "Google Pay",
        "com.phonepe.app" to "PhonePe",
        "net.one97.paytm" to "Paytm",
        "in.org.npci.upiapp" to "BHIM"
    )

    override fun onNotificationPosted(sbn: StatusBarNotification) {

        val appName = supportedApps[sbn.packageName] ?: return

        val notification = sbn.notification
        val extras = notification.extras

        val title = extras.getCharSequence(
            Notification.EXTRA_TITLE
        )?.toString() ?: ""

        val text = extras.getCharSequence(
            Notification.EXTRA_TEXT
        )?.toString() ?: ""

        val bigText = extras.getCharSequence(
            Notification.EXTRA_BIG_TEXT
        )?.toString() ?: ""

        val subText = extras.getCharSequence(
            Notification.EXTRA_SUB_TEXT
        )?.toString() ?: ""

        val message = "$title $text $bigText $subText"

        val lower = message.lowercase(Locale.ROOT)

        val incomingWords = listOf(
            "received", "credited", "deposited",
            "added to your account", "money received",
            "पैसे मिले", "प्राप्त", "जमा हुए"
        )

        val outgoingWords = listOf(
            "sent", "debited", "paid",
            "payment successful", "money transferred",
            "भेजे", "डेबिट", "भुगतान किया"
        )

        val type = when {
            outgoingWords.any { lower.contains(it) } -> "OUTGOING"
            incomingWords.any { lower.contains(it) } -> "INCOMING"
            else -> return
        }

        val amountRegex = Regex(
            """(?:₹|INR|Rs\.?)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)""",
            RegexOption.IGNORE_CASE
        )

        val amountMatch = amountRegex.find(message) ?: return
        val amount = amountMatch.groupValues[1]

        savePayment(
            amount = amount,
            type = type,
            appName = appName,
            notificationKey = sbn.key
        )

        if (type == "INCOMING") {
            playAlertSound()
        }
    }

    private fun savePayment(
        amount: String,
        type: String,
        appName: String,
        notificationKey: String
    ) {

        val prefs = getSharedPreferences(
            "PayAlertAI",
            MODE_PRIVATE
        )

        val lastKey = prefs.getString("last_notification_key", "")

        if (lastKey == notificationKey) return

        val payments = JSONArray(
            prefs.getString("payments", "[]") ?: "[]"
        )

        val record = JSONObject().apply {
            put("amount", amount)
            put("type", type)
            put("app", appName)
            put(
                "date",
                SimpleDateFormat(
                    "dd-MM-yyyy hh:mm a",
                    Locale.getDefault()
                ).format(Date())
            )
        }

        payments.put(record)

        val limitedPayments = JSONArray()

        val start = maxOf(0, payments.length() - 500)

        for (i in start until payments.length()) {
            limitedPayments.put(payments.getJSONObject(i))
        }

        prefs.edit()
            .putString("payments", limitedPayments.toString())
            .putString("last_notification_key", notificationKey)
            .apply()
    }

    private fun playAlertSound() {
        try {
            val tone = ToneGenerator(
                AudioManager.STREAM_NOTIFICATION,
                80
            )

            tone.startTone(
                ToneGenerator.TONE_PROP_BEEP,
                300
            )

            Handler(Looper.getMainLooper()).postDelayed({
                tone.release()
            }, 500)

        } catch (_: Exception) {
            // Sound unavailable
        }
    }
}
