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

    // English
    "received",
    "credited",
    "deposited",
    "money received",
    "amount received",
    "added to your account",
    "payment received",
    "cashback received",

    // Hindi
    "पैसे मिले",
    "राशि प्राप्त",
    "जमा हुए",
    "जमा किया गया",
    "पैसे प्राप्त",

    // Marathi
    "पैसे मिळाले",
    "रक्कम जमा",
    "खात्यात जमा",
    "रक्कम प्राप्त",
    "जमा झाले",

    // Gujarati
    "પૈસા મળ્યા",
    "રકમ જમા",
    "ખાતામાં જમા",
    "રકમ પ્રાપ્ત",
    "જમા થયા",

    // Bengali
    "টাকা পেয়েছেন",
    "টাকা জমা",
    "অ্যাকাউন্টে জমা",

    // Tamil
    "பணம் பெறப்பட்டது",
    "தொகை வரவு",
    "கணக்கில் வரவு",

    // Telugu
    "డబ్బు అందింది",
    "మొత్తం జమ",
    "ఖాతాలో జమ",

    // Kannada
    "ಹಣ ಸ್ವೀಕರಿಸಲಾಗಿದೆ",
    "ಹಣ ಜಮಾ",
    "ಖಾತೆಗೆ ಜಮಾ",

    // Malayalam
    "പണം ലഭിച്ചു",
    "തുക ക്രെഡിറ്റ്",
    "അക്കൗണ്ടിൽ നിക്ഷേപിച്ചു",

    // Punjabi
    "ਪੈਸੇ ਮਿਲੇ",
    "ਰਕਮ ਜਮ੍ਹਾਂ",
    "ਖਾਤੇ ਵਿੱਚ ਜਮ੍ਹਾਂ",

    // Urdu
    "رقم موصول",
    "پیسے موصول",
    "اکاؤنٹ میں جمع",

    // Odia
    "ଟଙ୍କା ମିଳିଲା",
    "ଟଙ୍କା ଜମା",
    "ଖାତାରେ ଜମା"
)

    private val outgoingWords = listOf(

    // English
    "sent",
    "debited",
    "paid",
    "payment successful",
    "money transferred",
    "amount transferred",
    "transfer successful",
    "paid successfully",

    // Hindi
    "भेजे",
    "डेबिट",
    "भुगतान किया",
    "राशि भेजी",
    "पैसे भेजे",

    // Marathi
    "पैसे पाठवले",
    "रक्कम वजा",
    "खात्यातून वजा",
    "पेमेंट केले",
    "रक्कम पाठवली",

    // Gujarati
    "પૈસા મોકલ્યા",
    "રકમ કપાઈ",
    "ખાતામાંથી કપાયા",
    "ચુકવણી કરી",

    // Bengali
    "টাকা পাঠানো হয়েছে",
    "টাকা কেটে নেওয়া",
    "পেমেন্ট করা হয়েছে",

    // Tamil
    "பணம் அனுப்பப்பட்டது",
    "தொகை பற்று",
    "பணம் செலுத்தப்பட்டது",

    // Telugu
    "డబ్బు పంపబడింది",
    "మొత్తం డెబిట్",
    "చెల్లింపు పూర్తయింది",

    // Kannada
    "ಹಣ ಕಳುಹಿಸಲಾಗಿದೆ",
    "ಹಣ ಕಡಿತ",
    "ಪಾವತಿ ಮಾಡಲಾಗಿದೆ",

    // Malayalam
    "പണം അയച്ചു",
    "തുക ഡെബിറ്റ്",
    "പണം അടച്ചു",

    // Punjabi
    "ਪੈਸੇ ਭੇਜੇ",
    "ਰਕਮ ਕੱਟੀ",
    "ਭੁਗਤਾਨ ਕੀਤਾ",

    // Urdu
    "رقم بھیجی",
    "پیسے بھیجے",
    "ادائیگی کی گئی",

    // Odia
    "ଟଙ୍କା ପଠାଗଲା",
    "ରାଶି କଟିଲା",
    "ପେମେଣ୍ଟ ହେଲା"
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
