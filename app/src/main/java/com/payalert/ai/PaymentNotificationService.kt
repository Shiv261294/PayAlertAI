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
import java.security.MessageDigest

class PaymentNotificationService : NotificationListenerService() {

    private val incomingWords = listOf(
        "received",
        "credited",
        "deposited",
        "money received",
        "amount received",
        "added to your account",
        "payment received",
        "cashback received",
        "पैसे मिले",
        "राशि प्राप्त",
        "जमा हुए",
        "जमा किया गया"
    )

    private val outgoingWords = listOf(
        "sent",
        "debited",
        "paid",
        "payment successful",
        "money transferred",
        "amount transferred",
        "transfer successful",
        "paid successfully",
        "भेजे",
        "डेबिट",
        "भुगतान किया",
        "राशि भेजी"
    )

    private val amountRegex = Regex(
        """(?:₹|INR|Rs\.?)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)""",
        RegexOption.IGNORE_CASE
    )

    override fun onNotificationPosted(sbn: StatusBarNotification) {

        try {

            if (sbn.packageName == packageName) return

            val notification = sbn.notification
            val extras = notification.extras ?: return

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

            // Identify payment direction

            val type = when {

                outgoingWords.any { lower.contains(it) } ->
                    "OUTGOING"

                incomingWords.any { lower.contains(it) } ->
                    "INCOMING"

                else -> return
            }

            // Extract payment amount

            val amountMatch = amountRegex.find(message) ?: return

            val amount = amountMatch.groupValues[1]
                .replace(",", "")

            if (amount.toDoubleOrNull() == null) return

            // Identify application name automatically

            val appName = getApplicationName(sbn.packageName)

            // Find transaction reference if available

            val referenceRegex = Regex(
                """(?:UTR|UPI\s*REF(?:ERENCE)?|REF(?:ERENCE)?\s*NO|TXN\s*ID|TRANSACTION\s*ID)\s*[:#-]?\s*([A-Za-z0-9]+)""",
                RegexOption.IGNORE_CASE
            )

            val reference = referenceRegex
                .find(message)
                ?.groupValues
                ?.getOrNull(1) ?: ""

            savePayment(
                amount = amount,
                type = type,
                appName = appName,
                notificationKey = sbn.key,
                notificationTime = sbn.postTime,
                reference = reference
            )

            playAlertSound(type)

        } catch (_: Exception) {
            // Ignore malformed notifications safely
        }
    }

    private fun getApplicationName(appPackage: String): String {

        return try {

            val appInfo = packageManager.getApplicationInfo(
                appPackage,
                0
            )

            packageManager.getApplicationLabel(appInfo).toString()

        } catch (_: Exception) {

            appPackage.substringAfterLast(".")
        }
    }

    private fun savePayment(
        amount: String,
        type: String,
        appName: String,
        notificationKey: String,
        notificationTime: Long,
        reference: String
    ) {

        val prefs = getSharedPreferences(
            "PayAlertAI",
            MODE_PRIVATE
        )

        val fingerprintSource = if (reference.isNotBlank()) {

    "$appName|$amount|$type|${reference.trim().uppercase(Locale.ROOT)}"

} else {

    "$notificationKey|$notificationTime|$amount|$type"
}

val fingerprint = MessageDigest
    .getInstance("SHA-256")
    .digest(fingerprintSource.toByteArray())
    .joinToString("") {
        "%02x".format(it)
    }

        // Prevent duplicate notification processing

        val savedIds = JSONArray(
            prefs.getString("processed_notifications", "[]") ?: "[]"
        )

        for (i in 0 until savedIds.length()) {
            if (savedIds.optString(i) == fingerprint) return
        }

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
                ).format(Date(notificationTime))
            )

            put("reference", reference)
        }

        payments.put(record)

        // Keep only latest 500 transactions

        val limitedPayments = JSONArray()

        val start = maxOf(0, payments.length() - 500)

        for (i in start until payments.length()) {
            limitedPayments.put(payments.getJSONObject(i))
        }

        // Keep only latest 500 duplicate fingerprints

        val updatedIds = JSONArray()

        val idStart = maxOf(0, savedIds.length() - 499)

        for (i in idStart until savedIds.length()) {
            updatedIds.put(savedIds.optString(i))
        }

        updatedIds.put(fingerprint)

        prefs.edit()
            .putString("payments", limitedPayments.toString())
            .putString("processed_notifications", updatedIds.toString())
            .apply()
    }

    private fun playAlertSound(type: String) {

    val prefs = getSharedPreferences(
        "PayAlertAI",
        MODE_PRIVATE
    )

    val enabled = if (type == "INCOMING") {
        prefs.getBoolean("incoming_sound_enabled", true)
    } else {
        prefs.getBoolean("outgoing_sound_enabled", true)
    }

    if (!enabled) return

    try {

        val tone = ToneGenerator(
            AudioManager.STREAM_NOTIFICATION,
            80
        )

        val toneType = if (type == "INCOMING") {
            ToneGenerator.TONE_PROP_ACK
        } else {
            ToneGenerator.TONE_PROP_BEEP
        }

        tone.startTone(toneType, 300)

        Handler(Looper.getMainLooper()).postDelayed({
            tone.release()
        }, 500)

    } catch (_: Exception) {
        // Sound unavailable
    }
}
}
