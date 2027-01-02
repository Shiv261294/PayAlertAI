package com.payalert.ai
import android.widget.Toast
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
import android.speech.tts.TextToSpeech
import java.math.BigDecimal
import android.speech.tts.UtteranceProgressListener
import android.util.Log

class PaymentNotificationService : NotificationListenerService() {
    override fun onListenerConnected() {
    super.onListenerConnected()

    Log.d(
        "PayAlertMonitor",
        "NOTIFICATION LISTENER CONNECTED SUCCESSFULLY"
    )
    }

    override fun onCreate() {
    super.onCreate()

    textToSpeech = TextToSpeech(this) { status ->

        if (status == TextToSpeech.SUCCESS) {
    ttsReady = true
    loadVoiceLanguage()

    textToSpeech?.setOnUtteranceProgressListener(
        object : UtteranceProgressListener() {

            override fun onStart(utteranceId: String?) {
                Log.d("PayAlertTTS", "Voice Started: $utteranceId")
            }

            override fun onDone(utteranceId: String?) {
                Log.d("PayAlertTTS", "Voice Completed: $utteranceId")
            }

            override fun onError(utteranceId: String?) {
                Log.e("PayAlertTTS", "Voice Error: $utteranceId")
            }
        }
    )

    Log.d("PayAlertTTS", "TTS Engine Initialized")
} else {
    Log.e("PayAlertTTS", "TTS Initialization Failed: $status")
}
    }
    }

private fun loadVoiceLanguage() {

    val prefs = getSharedPreferences(
        "PayAlertAI",
        MODE_PRIVATE
    )

    voiceLanguage = prefs.getString(
        "voice_language",
        "English"
    ) ?: "English"

    val locale = when (voiceLanguage) {
        "Hindi" -> Locale("hi", "IN")
        "Marathi" -> Locale("mr", "IN")
        else -> Locale("en", "IN")
    }

    val result = textToSpeech?.setLanguage(locale) ?: TextToSpeech.ERROR

Log.d(
    "PayAlertTTS",
    "Selected Language: $voiceLanguage, Language Result: $result"
)
}
    
    private var textToSpeech: TextToSpeech? = null
private var ttsReady = false

private var voiceLanguage = "English"

    private val incomingWords = listOf(

    // English
    "received", "credited", "deposited",
    "money received", "amount received",
    "added to your account", "payment received",
    "cashback received", "credit alert",
    "credited to your account", "upi received",
            "sent you",
    "received from",
    "has sent you",
    "money added",

    // Hindi
    "पैसे मिले", "राशि प्राप्त", "जमा हुए",
    "जमा किया गया", "पैसे प्राप्त", "खाते में जमा",
    "रकम जमा", "प्राप्त हुए",

    // Marathi
    "पैसे मिळाले", "रक्कम जमा",
    "खात्यात जमा", "रक्कम प्राप्त",
    "जमा झाले", "खात्यात जमा झाले",
    "पैसे जमा झाले", "रक्कम मिळाली",

    // Gujarati
    "પૈસા મળ્યા", "રકમ જમા",
    "ખાતામાં જમા", "રકમ પ્રાપ્ત",
    "જમા થયા", "પૈસા જમા થયા",
    "ખાતામાં જમા થયા", "રકમ મળી",

    // Bengali
    "টাকা পেয়েছেন", "টাকা জমা",
    "অ্যাকাউন্টে জমা", "টাকা পেয়েছেন",
    "জমা হয়েছে", "অর্থ জমা",

    // Tamil
    "பணம் பெறப்பட்டது", "தொகை வரவு",
    "கணக்கில் வரவு", "பணம் வந்தது",
    "வரவு வைக்கப்பட்டது",

    // Telugu
    "డబ్బు అందింది", "మొత్తం జమ",
    "ఖాతాలో జమ", "డబ్బు జమ",
    "ఖాతాకు జమ చేయబడింది",

    // Kannada
    "ಹಣ ಸ್ವೀಕರಿಸಲಾಗಿದೆ", "ಹಣ ಜಮಾ",
    "ಖಾತೆಗೆ ಜಮಾ", "ಹಣ ಬಂದಿದೆ",
    "ಖಾತೆಯಲ್ಲಿ ಜಮಾ",

    // Malayalam
    "പണം ലഭിച്ചു", "തുക ക്രെഡിറ്റ്",
    "അക്കൗണ്ടിൽ നിക്ഷേപിച്ചു",
    "പണം അക്കൗണ്ടിൽ ലഭിച്ചു",

    // Punjabi
    "ਪੈਸੇ ਮਿਲੇ", "ਰਕਮ ਜਮ੍ਹਾਂ",
    "ਖਾਤੇ ਵਿੱਚ ਜਮ੍ਹਾਂ", "ਪੈਸੇ ਜਮ੍ਹਾਂ ਹੋਏ",

    // Urdu
    "رقم موصول", "پیسے موصول",
    "اکاؤنٹ میں جمع", "رقم جمع ہوئی",

    // Odia
    "ଟଙ୍କା ମିଳିଲା", "ଟଙ୍କା ଜମା",
    "ଖାତାରେ ଜମା", "ରାଶି ଜମା ହେଲା"
)

private val outgoingWords = listOf(

    // English
    "debited", 
    "money transferred",
    "amount transferred", "transfer successful",
    "paid successfully", "debit alert",
    "debited from your account", "upi payment sent",

    // Hindi
    "भेजे", "डेबिट", "भुगतान किया",
    "राशि भेजी", "पैसे भेजे",
    "खाते से कटे", "राशि काटी गई",
    "भुगतान सफल",

    // Marathi
    "पैसे पाठवले", "रक्कम वजा",
    "खात्यातून वजा", "पेमेंट केले",
    "रक्कम पाठवली", "पैसे कापले",
    "खात्यातून पैसे गेले",

    // Gujarati
    "પૈસા મોકલ્યા", "રકમ કપાઈ",
    "ખાતામાંથી કપાયા", "ચુકવણી કરી",
    "પૈસા કપાયા", "ચુકવણી સફળ",

    // Bengali
    "টাকা পাঠানো হয়েছে", "টাকা কেটে নেওয়া",
    "পেমেন্ট করা হয়েছে", "টাকা পাঠিয়েছেন",
    "অ্যাকাউন্ট থেকে কাটা হয়েছে",

    // Tamil
    "பணம் அனுப்பப்பட்டது", "தொகை பற்று",
    "பணம் செலுத்தப்பட்டது", "பணம் அனுப்பியுள்ளீர்கள்",
    "தொகை கழிக்கப்பட்டது",

    // Telugu
    "డబ్బు పంపబడింది", "మొత్తం డెబిట్",
    "చెల్లింపు పూర్తయింది", "డబ్బు కట్",
    "ఖాతా నుండి డెబిట్",

    // Kannada
    "ಹಣ ಕಳುಹಿಸಲಾಗಿದೆ", "ಹಣ ಕಡಿತ",
    "ಪಾವತಿ ಮಾಡಲಾಗಿದೆ", "ಖಾತೆಯಿಂದ ಕಡಿತ",
    "ಹಣ ಕಳುಹಿಸಿದಿರಿ",

    // Malayalam
    "പണം അയച്ചു", "തുക ഡെബിറ്റ്",
    "പണം അടച്ചു", "അക്കൗണ്ടിൽ നിന്ന് കുറച്ചു",

    // Punjabi
    "ਪੈਸੇ ਭੇਜੇ", "ਰਕਮ ਕੱਟੀ",
    "ਭੁਗਤਾਨ ਕੀਤਾ", "ਖਾਤੇ ਵਿੱਚੋਂ ਕੱਟੇ",

    // Urdu
    "رقم بھیجی", "پیسے بھیجے",
    "ادائیگی کی گئی", "اکاؤنٹ سے رقم کٹی",

    // Odia
    "ଟଙ୍କା ପଠାଗଲା", "ରାଶି କଟିଲା",
    "ପେମେଣ୍ଟ ହେଲା", "ଖାତାରୁ କଟିଲା"
)

    private val amountRegex = Regex(
    """(?:₹|INR|Rs\.?|रु\.?|₨)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)|([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*(?:₹|INR|Rs\.?|रुपये|रुपए|रु\.?|રૂપીયા|টাকা|ரூபாய்|రూపాయలు|ರೂಪಾಯಿ|രൂപ|روپے|ଟଙ୍କା)""",
    RegexOption.IGNORE_CASE
)
private fun normalizeDigits(input: String): String {

    val digitMaps = mapOf(
        '०' to '0', '१' to '1', '२' to '2',
        '३' to '3', '४' to '4', '५' to '5',
        '६' to '6', '७' to '7', '८' to '8',
        '९' to '9',

        '૦' to '0', '૧' to '1', '૨' to '2',
        '૩' to '3', '૪' to '4', '૫' to '5',
        '૬' to '6', '૭' to '7', '૮' to '8',
        '૯' to '9',

        '০' to '0', '১' to '1', '২' to '2',
        '৩' to '3', '৪' to '4', '৫' to '5',
        '৬' to '6', '৭' to '7', '৮' to '8',
        '৯' to '9'
    )

    return input.map { digitMaps[it] ?: it }.joinToString("")
}

private fun speakAnnouncement(
    amount: String,
    type: String
) {
    if (!ttsReady) return

    val message = buildAnnouncement(amount, type)

    if (message.isBlank()) return

    textToSpeech?.speak(
        message,
        TextToSpeech.QUEUE_ADD,
        null,
        "PAYALERT_${System.currentTimeMillis()}"
    )
}

private fun buildAnnouncement(
    amount: String,
    type: String
): String {

    val value = try {
        BigDecimal(amount)
    } catch (_: Exception) {
        return ""
    }

    if (value < BigDecimal.ZERO) return ""

    val rupees = value.toBigInteger()
    val paise = value
        .remainder(BigDecimal.ONE)
        .movePointRight(2)
        .toInt()

    val prefs = getSharedPreferences(
        "PayAlertAI",
        MODE_PRIVATE
    )

    val language = prefs.getString(
        "voice_language",
        "English"
    ) ?: "English"

    val incoming = type == "INCOMING"

    val amountText = if (paise > 0) {
        "$rupees ${if (language == "Hindi") "रुपये" else if (language == "Marathi") "रुपये" else "rupees"} $paise ${if (language == "Hindi") "पैसे" else if (language == "Marathi") "पैसे" else "paise"}"
    } else {
        "$rupees ${if (language == "Hindi") "रुपये" else if (language == "Marathi") "रुपये" else "rupees"}"
    }

    return when (language) {

        "Hindi" -> {
            if (incoming) {
                "$amountText प्राप्त हुए"
            } else {
                "$amountText भेजे गए"
            }
        }

        "Marathi" -> {
            if (incoming) {
                "$amountText जमा झाले"
            } else {
                "$amountText पाठवले गेले"
            }
        }

        else -> {
            if (incoming) {
                "$amountText received"
            } else {
                "$amountText sent"
            }
        }
    }
}
    
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        Log.d(
    "PayAlertMonitor",
    "NOTIFICATION RECEIVED FROM: ${sbn.packageName}"
)
        Handler(Looper.getMainLooper()).post {
    Toast.makeText(
        applicationContext,
        "Notification Source: ${sbn.packageName}",
        Toast.LENGTH_LONG
    ).show()
        }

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
            Log.d(
    "PayAlertDuplicate",
    "SOURCE=${sbn.packageName} | TITLE=$title | TEXT=$text | BIGTEXT=$bigText | SUBTEXT=$subText"
)

Handler(Looper.getMainLooper()).post {
    Toast.makeText(
        applicationContext,
        message,
        Toast.LENGTH_LONG
    ).show()
}
            Log.d(
    "PayAlertMonitor",
    "NOTIFICATION CONTENT: $message"
)
            val lower = message.lowercase(Locale.ROOT)

            // Identify payment direction

            val type = when {

    incomingWords.any { lower.contains(it) } ->
        "INCOMING"

    outgoingWords.any { lower.contains(it) } ->
        "OUTGOING"

    else -> return
}
            // Extract payment amount

            val normalizedMessage = normalizeDigits(message)

val amountMatch = amountRegex.find(normalizedMessage) ?: return

val amount = (
    amountMatch.groupValues[1].ifBlank {
        amountMatch.groupValues[2]
    }
).replace(",", "")

if (amount.toDoubleOrNull() == null) return

            if (amount.toDoubleOrNull() == null) return

            // Identify application name automatically

            val appName = getApplicationName(sbn.packageName)

            // Find transaction reference if available

            // Improved multilingual transaction reference detection

val referenceRegex = Regex(
    """(?:UTR(?:\s*(?:NO|NUMBER))?|UPI\s*(?:REF(?:ERENCE)?|TXN|TRANSACTION)\s*(?:NO|NUMBER|ID)?|REF(?:ERENCE)?\s*(?:NO|NUMBER|ID)|TXN\s*(?:ID|NO|NUMBER|REF)|TRANSACTION\s*(?:ID|NO|NUMBER|REF)|RRN|BANK\s*REF(?:ERENCE)?|TRANS(?:ACTION)?\s*REF(?:ERENCE)?|व्यवहार\s*(?:क्रमांक|आईडी)|संदर्भ\s*क्रमांक|વ્યવહાર\s*(?:નંબર|આઈડી)|સંદર્ભ\s*નંબર|লেনদেন\s*আইডি|பரிவர்த்தனை\s*(?:எண்|ஐடி)|లావాదేవీ\s*(?:నంబర్|ఐడి)|ವಹಿವಾಟು\s*(?:ಸಂಖ್ಯೆ|ಐಡಿ)|ഇടപാട്\s*(?:നമ്പർ|ഐഡി)|ਲੈਣ-ਦੇਣ\s*(?:ਨੰਬਰ|ਆਈਡੀ)|لین\s*دین\s*(?:نمبر|آئی ڈی)|କାରବାର\s*(?:ନମ୍ବର|ଆଇଡି))\s*[:#=-]?\s*([A-Za-z0-9/-]+)""",
    RegexOption.IGNORE_CASE
)

val reference = referenceRegex
    .find(message)
    ?.groupValues
    ?.getOrNull(1)
    ?: ""

            val isNewPayment = savePayment(
    amount = amount,
    type = type,
    appName = appName,
    notificationKey = sbn.key,
    notificationTime = sbn.postTime,
    reference = reference
)

if (isNewPayment) {
    playAlertSound(type)
    speakAnnouncement(amount, type)
}
        } catch (e: Exception) {
    Log.e(
        "PayAlertMonitor",
        "NOTIFICATION PROCESSING ERROR",
        e
    )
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
): Boolean {

    val prefs = getSharedPreferences(
        "PayAlertAI",
        MODE_PRIVATE
    )

    val payments = JSONArray(
        prefs.getString("payments", "[]") ?: "[]"
    )

    val normalizedAmount = try {
        BigDecimal(amount).stripTrailingZeros().toPlainString()
    } catch (_: Exception) {
        amount
    }

    val cleanReference = reference
        .trim()
        .uppercase(Locale.ROOT)

    val isSms = appName.contains(
        "message",
        ignoreCase = true
    ) || appName.contains(
        "sms",
        ignoreCase = true
    )

    val finalAppName = if (isSms) {
        "Bank SMS"
    } else {
        appName
    }

    val dateFormat = SimpleDateFormat(
        "dd-MM-yyyy hh:mm a",
        Locale.getDefault()
    )

    // Check existing transactions

    for (i in 0 until payments.length()) {

        val old = payments.optJSONObject(i) ?: continue

        val oldAmount = try {
            BigDecimal(
                old.optString("amount")
            ).stripTrailingZeros().toPlainString()
        } catch (_: Exception) {
            old.optString("amount")
        }

        val oldType = old.optString("type")

        val oldReference = old.optString("reference")
            .trim()
            .uppercase(Locale.ROOT)

        val oldTime = old.optLong(
            "timestamp",
            0L
        )

        val timeDifference = if (oldTime > 0L) {
            kotlin.math.abs(notificationTime - oldTime)
        } else {
            Long.MAX_VALUE
        }

        val samePaymentByReference =
            cleanReference.isNotBlank() &&
            oldReference.isNotBlank() &&
            cleanReference == oldReference &&
            normalizedAmount == oldAmount &&
            type == oldType

        val differentSource =
            old.optString("app") != finalAppName

        val samePaymentByTime =
            cleanReference.isBlank() &&
            oldReference.isBlank() &&
            normalizedAmount == oldAmount &&
            type == oldType &&
            differentSource &&
            timeDifference <= 120000L

        if (samePaymentByReference || samePaymentByTime) {

            // Prefer UPI app name over Bank SMS

            if (old.optString("app") == "Bank SMS" &&
                finalAppName != "Bank SMS"
            ) {
                old.put("app", finalAppName)
            }

            if (oldReference.isBlank() &&
                cleanReference.isNotBlank()
            ) {
                old.put("reference", cleanReference)
            }

            old.put("timestamp", notificationTime)

            prefs.edit()
                .putString("payments", payments.toString())
                .apply()

            Log.d(
                "PayAlertDuplicate",
                "Duplicate payment detected and merged"
            )

            return false
        }
    }

    // Save new transaction

    val record = JSONObject().apply {

        put("amount", normalizedAmount)
        put("type", type)
        put("app", finalAppName)

        put(
            "date",
            dateFormat.format(Date(notificationTime))
        )

        put("timestamp", notificationTime)
        put("reference", cleanReference)
    }

    payments.put(record)

    // Keep latest 500 transactions

    val limitedPayments = JSONArray()

    val start = maxOf(0, payments.length() - 500)

    for (i in start until payments.length()) {
        limitedPayments.put(
            payments.getJSONObject(i)
        )
    }

    prefs.edit()
        .putString("payments", limitedPayments.toString())
        .apply()

    Log.d(
        "PayAlertDuplicate",
        "New payment saved: $finalAppName - $normalizedAmount"
    )

    return true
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

override fun onDestroy() {
    textToSpeech?.stop()
    textToSpeech?.shutdown()
    textToSpeech = null
    ttsReady = false

    super.onDestroy()
}
    
}
