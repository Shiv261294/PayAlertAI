package com.payalert.ai

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Handler
import android.os.Looper
import android.app.Notification
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.security.MessageDigest
import java.math.BigDecimal
import java.util.Calendar

class PaymentNotificationService : NotificationListenerService() {

    companion object {
        private const val TAG = "PayAlertMonitor"
        private const val DUPLICATE_TAG = "PayAlertDuplicate"
        private const val PREFS = "PayAlertAI"
    }

    private var textToSpeech: TextToSpeech? = null
    private var ttsReady = false
    private var voiceLanguage = "English"

    override fun onListenerConnected() {
        super.onListenerConnected()
        Log.d(TAG, "NOTIFICATION LISTENER CONNECTED")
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
                            Log.d("PayAlertTTS", "Voice Started")
                        }

                        override fun onDone(utteranceId: String?) {
                            Log.d("PayAlertTTS", "Voice Completed")
                        }

                        override fun onError(utteranceId: String?) {
                            Log.e("PayAlertTTS", "Voice Error")
                        }
                    }
                )

                Log.d("PayAlertTTS", "TTS Initialized")
            } else {
                Log.e("PayAlertTTS", "TTS Initialization Failed")
            }
        }
    }

    private fun loadVoiceLanguage() {
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)

        voiceLanguage = prefs.getString(
            "voice_language",
            "English"
        ) ?: "English"

        val locale = when (voiceLanguage) {
            "Hindi" -> Locale("hi", "IN")
            "Marathi" -> Locale("mr", "IN")
            else -> Locale("en", "IN")
        }

        val result = textToSpeech?.setLanguage(locale)
            ?: TextToSpeech.ERROR

        Log.d("PayAlertTTS", "Language=$voiceLanguage Result=$result")
    }

    // PAYMENT KEYWORDS

    private val incomingWords = listOf(
        "received",
        "credited",
        "deposited",
        "money received",
        "amount received",
        "payment received",
        "received from",
        "credited by",
        "credited to your account",
        "money added",
        "upi received",
        "पैसे मिले",
        "राशि प्राप्त",
        "जमा हुए",
        "खाते में जमा",
        "पैसे मिळाले",
        "रक्कम जमा",
        "खात्यात जमा",
        "रक्कम मिळाली",
        "પૈસા મળ્યા",
        "રકમ જમા",
        "ખાતામાં જમા"
    )

    private val outgoingWords = listOf(
        "debited",
        "debited by",
        "money transferred",
        "amount transferred",
        "transfer successful",
        "paid successfully",
        "debit alert",
        "upi payment sent",
        "sent to",
        "payment sent",
        "भेजे",
        "डेबिट",
        "भुगतान किया",
        "पैसे भेजे",
        "पैसे पाठवले",
        "रक्कम वजा",
        "खात्यातून वजा",
        "પૈસા મોકલ્યા",
        "રકમ કપાઈ"
    )

    // AMOUNT DETECTION

    private val amountRegex = Regex(
        """(?:₹|INR|Rs\.?|रु\.?|₨)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)|([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*(?:₹|INR|Rs\.?|रुपये|रुपए|रु\.?)""",
        RegexOption.IGNORE_CASE
    )

    private fun normalizeDigits(input: String): String {
        val maps = mapOf(
            '०' to '0', '१' to '1', '२' to '2',
            '३' to '3', '४' to '4', '५' to '5',
            '६' to '6', '७' to '7', '८' to '8',
            '९' to '9',
            '૦' to '0', '૧' to '1', '૨' to '2',
            '૩' to '3', '૪' to '4', '૫' to '5',
            '૬' to '6', '૭' to '7', '૮' to '8',
            '૯' to '9'
        )

        return input.map { maps[it] ?: it }.joinToString("")
    }

    // APP IDENTIFICATION

    private fun getApplicationName(
        packageName: String,
        message: String
    ): String {
        val lower = message.lowercase(Locale.ROOT)

        return when {
            packageName == "com.phonepe.app" -> "PhonePe"
            packageName == "com.google.android.apps.nbu.paisa.user" -> "Google Pay"
            packageName == "net.one97.paytm" -> "Paytm"
            packageName == "in.org.npci.upiapp" -> "BHIM"
            isBankSms(packageName, lower) -> "Bank SMS"

            packageName.contains("messaging") ||
            packageName.contains("messages") ||
            packageName.contains("sms") -> "Bank SMS"

            packageName == "android" -> "UPI Notification"

            else -> {
                try {
                    val info = packageManager.getApplicationInfo(packageName, 0)
                    packageManager.getApplicationLabel(info).toString()
                } catch (_: Exception) {
                    "UPI Notification"
                }
            }
        }
    }

    private fun isBankSms(
        packageName: String,
        message: String
    ): Boolean {
        val smsPackage =
            packageName.contains("messaging") ||
            packageName.contains("messages") ||
            packageName.contains("sms")

        val bankContent =
            message.contains("a/c") ||
            message.contains("account") ||
            message.contains("credited by") ||
            message.contains("debited by") ||
            message.contains("via upi") ||
            message.contains("bank")

        return smsPackage || (
            packageName == "android" &&
            bankContent &&
            (
                message.contains("credited") ||
                message.contains("debited")
            )
        )
    }

    // TRANSACTION IDENTIFIERS

    private fun extractTransactionIdentifiers(
        message: String
    ): Set<String> {

        val result = mutableSetOf<String>()

        val utrPattern = Regex(
            """\b(?:UTR|RRN|REF(?:ERENCE)?\s*(?:NO\.?|NUMBER|ID))\s*[:#=-]?\s*([A-Z0-9/-]{8,30})""",
            RegexOption.IGNORE_CASE
        )

        val transactionPattern = Regex(
            """\b(?:PHONEPE\s+)?TRANSACTION\s+ID\s*[:#=-]?\s*([A-Z0-9/-]{8,40})""",
            RegexOption.IGNORE_CASE
        )

        val upiPattern = Regex(
            """\bUPI\s*(?:TXN|TRANSACTION)\s*(?:ID|NO|NUMBER)\s*[:#=-]?\s*([A-Z0-9/-]{8,40})""",
            RegexOption.IGNORE_CASE
        )

        utrPattern.findAll(message).forEach {
            result.add("REF:${it.groupValues[1].uppercase(Locale.ROOT)}")
        }

        transactionPattern.findAll(message).forEach {
            result.add("TXN:${it.groupValues[1].uppercase(Locale.ROOT)}")
        }

        upiPattern.findAll(message).forEach {
            result.add("TXN:${it.groupValues[1].uppercase(Locale.ROOT)}")
        }

        return result
    }

    // SENDER AND RECEIVER NAME

    private fun cleanPersonName(value: String): String {
        return value
            .replace(
                Regex("""(?i)\b(from|to|via|on|at|upi|bank)\b.*$"""),
                ""
            )
            .replace(Regex("""[^A-Za-z.' -]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .trim(':', '-', '.', ' ')
            .take(45)
    }

    private fun extractPersonNames(
        message: String,
        type: String
    ): Pair<String, String> {

        var sender = ""
        var receiver = ""

        if (type == "INCOMING") {

            val phonePePattern = Regex(
                """([A-Za-z][A-Za-z.' -]{0,35}?)\s+sent\s+[₹]?\s*[0-9][0-9,]*(?:\.[0-9]{1,2})?\s+to you\b""",
                RegexOption.IGNORE_CASE
            )

            val bankPattern = Regex(
                """\bfrom\s+(.+?)\s+(?:via|ref(?:erence)?\s*(?:no|number)|utr)\b""",
                RegexOption.IGNORE_CASE
            )

            val match = bankPattern.find(message)
                ?: phonePePattern.find(message)

            if (match != null) {
                sender = cleanPersonName(match.groupValues[1])
            }

            receiver = "You"

        } else {

            val patterns = listOf(
                Regex(
                    """\b(?:paid to|sent to|transferred to|payment to)\s+(.+?)(?:\s+(?:via|using|on|ref(?:erence)?|upi)\b|[.,]|$)""",
                    RegexOption.IGNORE_CASE
                ),
                Regex(
                    """\bto\s+([A-Za-z][A-Za-z.' -]{1,35}?)(?:\s+via\b|[.,]|$)""",
                    RegexOption.IGNORE_CASE
                )
            )

            for (pattern in patterns) {
                val match = pattern.find(message)

                if (match != null) {
                    receiver = cleanPersonName(match.groupValues[1])
                    if (receiver.isNotBlank()) break
                }
            }

            sender = "You"
        }

        Log.d(TAG, "SENDER=$sender RECEIVER=$receiver")

        return Pair(sender, receiver)
    }

    private fun getCounterparty(
        type: String,
        sender: String,
        receiver: String
    ): String {
        return if (type == "INCOMING") sender else receiver
    }

    private fun normalizePersonName(name: String): Set<String> {
        val ignored = setOf(
            "mr", "mrs", "ms", "you", "upi",
            "bank", "payment", "account", "shri", "smt"
        )

        return name.lowercase(Locale.ROOT)
            .replace(Regex("""[^a-z ]"""), " ")
            .split(Regex("""\s+"""))
            .filter { it.length >= 3 && it !in ignored }
            .toSet()
    }

    private fun namesMatch(
        first: String,
        second: String
    ): Boolean {
        if (first.isBlank() || second.isBlank()) return false

        val a = normalizePersonName(first)
        val b = normalizePersonName(second)

        if (a.isEmpty() || b.isEmpty()) return false

        return a.intersect(b).isNotEmpty()
    }

    private fun sameLocalDay(
        firstTime: Long,
        secondTime: Long
    ): Boolean {
        val first = Calendar.getInstance().apply {
            timeInMillis = firstTime
        }

        val second = Calendar.getInstance().apply {
            timeInMillis = secondTime
        }

        return first.get(Calendar.YEAR) == second.get(Calendar.YEAR) &&
            first.get(Calendar.DAY_OF_YEAR) == second.get(Calendar.DAY_OF_YEAR)
    }

    // NOTIFICATION PROCESSING

    override fun onNotificationPosted(sbn: StatusBarNotification) {

        try {
            if (sbn.packageName == packageName) return

            val extras = sbn.notification.extras ?: return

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

            Log.d("PayAlertDebug", "PACKAGE=${sbn.packageName}")
            Log.d("PayAlertDebug", "TITLE=$title")
            Log.d("PayAlertDebug", "TEXT=$text")
            Log.d("PayAlertDebug", "BIGTEXT=$bigText")

            Log.d(TAG, "SOURCE=${sbn.packageName} CONTENT=$message")

            val lower = message.lowercase(Locale.ROOT)
            val normalized = normalizeDigits(message)

            val type = when {

                Regex(
                    """\bsent\s+[₹]?\s*[0-9][0-9,]*(?:\.[0-9]{1,2})?\s+to you\b""",
                    RegexOption.IGNORE_CASE
                ).containsMatchIn(normalized) -> "INCOMING"

                incomingWords.any { lower.contains(it) } -> "INCOMING"

                outgoingWords.any { lower.contains(it) } -> "OUTGOING"

                else -> return
            }

            val match = amountRegex.find(normalized)

            val amount = if (match != null) {

                (
                    match.groupValues[1].ifBlank {
                        match.groupValues[2]
                    }
                ).replace(",", "")

            } else {

                val phonePeMatch = Regex(
                    """\bsent\s+[₹]?\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s+to you\b""",
                    RegexOption.IGNORE_CASE
                ).find(normalized) ?: return

                phonePeMatch.groupValues[1].replace(",", "")
            }

            val amountValue = try {
                BigDecimal(amount)
            } catch (_: Exception) {
                return
            }

            if (amountValue <= BigDecimal.ZERO) return

            val appName = getApplicationName(
                sbn.packageName,
                message
            )

            val identifiers = extractTransactionIdentifiers(message)
            val reference = identifiers.joinToString("|")

            val names = extractPersonNames(message, type)

            val isNew = savePayment(
                amount = amountValue.toPlainString(),
                type = type,
                appName = appName,
                notificationKey = sbn.key,
                notificationTime = sbn.postTime,
                reference = reference,
                message = message,
                packageName = sbn.packageName,
                senderName = names.first,
                receiverName = names.second
            )

            if (isNew) {
                playAlertSound(type)
                speakAnnouncement(amountValue.toPlainString(), type)
            }

        } catch (e: Exception) {
            Log.e(TAG, "NOTIFICATION PROCESSING ERROR", e)
        }
    }

    // DUPLICATE DETECTION

    private fun savePayment(
        amount: String,
        type: String,
        appName: String,
        notificationKey: String,
        notificationTime: Long,
        reference: String,
        message: String,
        packageName: String,
        senderName: String,
        receiverName: String
    ): Boolean {

        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)

        val payments = JSONArray(
            prefs.getString("payments", "[]") ?: "[]"
        )

        val currentIds = reference
            .split("|")
            .filter { it.isNotBlank() }
            .toSet()

        val normalizedAmount = BigDecimal(amount)
            .stripTrailingZeros()
            .toPlainString()

        val isBankConfirmation = appName == "Bank SMS"

        val fingerprint = createHash(
            "$packageName|${message.trim().lowercase(Locale.ROOT)}"
        )

        val currentCounterparty = getCounterparty(
            type,
            senderName,
            receiverName
        )

        val candidates = mutableListOf<Int>()

        for (i in 0 until payments.length()) {

            val old = payments.optJSONObject(i) ?: continue

            val oldAmount = try {
                BigDecimal(old.optString("amount"))
                    .stripTrailingZeros()
                    .toPlainString()
            } catch (_: Exception) {
                old.optString("amount")
            }

            val oldType = old.optString("type")

            val oldIds = old.optString("reference")
                .split("|")
                .filter { it.isNotBlank() }
                .toSet()

            val exactDuplicate =
                old.optString("notificationFingerprint") == fingerprint

            val sameIdentifier =
                currentIds.isNotEmpty() &&
                oldIds.isNotEmpty() &&
                currentIds.intersect(oldIds).isNotEmpty()

            val samePaymentById =
                sameIdentifier &&
                normalizedAmount == oldAmount &&
                type == oldType

            if (exactDuplicate || samePaymentById) {

                mergePayment(
                    old,
                    currentIds,
                    senderName,
                    receiverName,
                    isBankConfirmation
                )

                prefs.edit()
                    .putString("payments", payments.toString())
                    .apply()

                Log.d(DUPLICATE_TAG, "Existing payment merged by identifier")
                return false
            }

            val oldTime = old.optLong("timestamp", 0L)

            val oldCounterparty = getCounterparty(
                oldType,
                old.optString("sender_name"),
                old.optString("receiver_name")
            )

            val oldIsBank = old.optString("app") == "Bank SMS"

            val oneIsBankAndOneIsUpi =
                isBankConfirmation != oldIsBank

            val fallbackMatch =
                oneIsBankAndOneIsUpi &&
                normalizedAmount == oldAmount &&
                type == oldType &&
                oldTime > 0L &&
                sameLocalDay(notificationTime, oldTime) &&
                namesMatch(currentCounterparty, oldCounterparty)

            if (fallbackMatch) {
                candidates.add(i)
            }
        }

        if (candidates.size == 1) {

            val old = payments.optJSONObject(candidates[0])

            if (old != null) {

                mergePayment(
                    old,
                    currentIds,
                    senderName,
                    receiverName,
                    isBankConfirmation
                )

                prefs.edit()
                    .putString("payments", payments.toString())
                    .apply()

                Log.d(DUPLICATE_TAG, "Fallback payment match merged")
                return false
            }
        }

        if (candidates.size > 1) {
            Log.w(
                DUPLICATE_TAG,
                "Multiple possible matches. Keeping separate to prevent wrong merge."
            )
        }

        // NEW PAYMENT

        val record = JSONObject().apply {

            put("amount", normalizedAmount)
            put("type", type)
            put("app", appName)

            put(
                "date",
                SimpleDateFormat(
                    "dd-MM-yyyy hh:mm a",
                    Locale.getDefault()
                ).format(Date(notificationTime))
            )

            put("timestamp", notificationTime)
            put("reference", reference)

            put("sender_name", senderName)
            put("receiver_name", receiverName)

            put("notificationFingerprint", fingerprint)
            put("notificationKey", notificationKey)
            put("sourcePackage", packageName)

            put("bank_confirmed", isBankConfirmation)

            put(
                "payment_status",
                if (isBankConfirmation) {
                    "BANK_CONFIRMED"
                } else {
                    "UPI_NOTIFICATION_RECEIVED"
                }
            )

            put(
                "confirmation_source",
                if (isBankConfirmation) "Bank SMS" else ""
            )

            put(
                "bank_confirmed_at",
                if (isBankConfirmation) System.currentTimeMillis() else 0L
            )
        }

        payments.put(record)

        prefs.edit()
            .putString("payments", payments.toString())
            .apply()

        Log.d(
            TAG,
            "NEW PAYMENT: $normalizedAmount Status=${record.optString("payment_status")} Sender=$senderName Receiver=$receiverName"
        )

        return true
    }

    private fun mergePayment(
        old: JSONObject,
        currentIds: Set<String>,
        senderName: String,
        receiverName: String,
        isBankConfirmation: Boolean
    ) {

        val oldIds = old.optString("reference")
            .split("|")
            .filter { it.isNotBlank() }
            .toSet()

        if (currentIds.isNotEmpty()) {
            old.put(
                "reference",
                (oldIds + currentIds).distinct().joinToString("|")
            )
        }

        if (old.optString("sender_name").isBlank() && senderName.isNotBlank()) {
            old.put("sender_name", senderName)
        }

        if (old.optString("receiver_name").isBlank() && receiverName.isNotBlank()) {
            old.put("receiver_name", receiverName)
        }

        if (isBankConfirmation) {
            old.put("bank_confirmed", true)
            old.put("bank_confirmed_at", System.currentTimeMillis())
            old.put("confirmation_source", "Bank SMS")
            old.put("payment_status", "BANK_CONFIRMED")
        }
    }

    // HASH GENERATION

    private fun createHash(input: String): String {
        return MessageDigest
            .getInstance("SHA-256")
            .digest(input.toByteArray())
            .joinToString("") {
                "%02x".format(it)
            }
    }

    // VOICE ANNOUNCEMENT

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

        val rupees = value.toBigInteger()

        val paise = value
            .remainder(BigDecimal.ONE)
            .movePointRight(2)
            .toInt()

        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)

        val language = prefs.getString(
            "voice_language",
            "English"
        ) ?: "English"

        val incoming = type == "INCOMING"

        val currency = when (language) {
            "Hindi" -> "रुपये"
            "Marathi" -> "रुपये"
            else -> "rupees"
        }

        val paiseText = when (language) {
            "Hindi" -> "पैसे"
            "Marathi" -> "पैसे"
            else -> "paise"
        }

        val amountText = if (paise > 0) {
            "$rupees $currency $paise $paiseText"
        } else {
            "$rupees $currency"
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

    // ALERT SOUND

    private fun playAlertSound(type: String) {

        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)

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

        } catch (e: Exception) {
            Log.e(TAG, "ALERT SOUND ERROR", e)
        }
    }

    // SERVICE DESTROY

    override fun onDestroy() {
        textToSpeech?.stop()
        textToSpeech?.shutdown()
        textToSpeech = null
        ttsReady = false
        super.onDestroy()
    }
}
