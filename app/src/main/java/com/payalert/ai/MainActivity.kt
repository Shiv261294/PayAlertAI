package com.payalert.ai

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    // =====================================
// PAYALERT AI - LANGUAGE SYSTEM
// =====================================

private fun tr(key: String): String {

    val lang = getSharedPreferences(
        "PayAlertAI",
        MODE_PRIVATE
    ).getString("app_language", "en") ?: "en"

    val translations = mapOf(

        "dashboard" to arrayOf(
            "Dashboard", "डैशबोर्ड", "डॅशबोर्ड",
            "ડેશબોર્ડ", "ড্যাশবোর্ড", "டாஷ்போர்டு",
            "డాష్‌బోర్డ్", "ಡ್ಯಾಶ್‌ಬೋರ್ಡ್",
            "ഡാഷ്ബോർഡ്", "ਡੈਸ਼ਬੋਰਡ", "ڈیش بورڈ",
            "ଡ୍ୟାସବୋର୍ଡ"
        ),

        "settings" to arrayOf(
            "Settings", "सेटिंग्स", "सेटिंग्ज",
            "સેટિંગ્સ", "সেটিংস", "அமைப்புகள்",
            "సెట్టింగ్స్", "ಸೆಟ್ಟಿಂಗ್‌ಗಳು",
            "ക്രമീകരണങ്ങൾ", "ਸੈਟਿੰਗਾਂ", "ترتیبات",
            "ସେଟିଂସ୍"
        ),

        "reports" to arrayOf(
            "Reports & Analytics", "रिपोर्ट और विश्लेषण",
            "अहवाल आणि विश्लेषण", "રિપોર્ટ અને વિશ્લેષણ",
            "রিপোর্ট ও বিশ্লেষণ", "அறிக்கைகள் மற்றும் பகுப்பாய்வு",
            "నివేదికలు మరియు విశ్లేషణ",
            "ವರದಿಗಳು ಮತ್ತು ವಿಶ್ಲೇಷಣೆ",
            "റിപ്പോർട്ടുകളും വിശകലനവും",
            "ਰਿਪੋਰਟਾਂ ਅਤੇ ਵਿਸ਼ਲੇਸ਼ਣ",
            "رپورٹس اور تجزیات", "ରିପୋର୍ଟ ଏବଂ ବିଶ୍ଳେଷଣ"
        ),

        "total_payments" to arrayOf(
            "Total Payments", "कुल भुगतान", "एकूण पेमेंट",
            "કુલ ચુકવણી", "মোট পেমেন্ট", "மொத்தப் பணப்பரிவர்த்தனைகள்",
            "మొత్తం చెల్లింపులు", "ಒಟ್ಟು ಪಾವತಿಗಳು",
            "ആകെ പേയ്‌മെന്റുകൾ", "ਕੁੱਲ ਭੁਗਤਾਨ",
            "کل ادائیگیاں", "ମୋଟ ପେମେଣ୍ଟ"
        ),

        "money_received" to arrayOf(
            "Money Received", "प्राप्त धन", "मिळालेले पैसे",
            "મળેલ નાણાં", "প্রাপ্ত অর্থ", "பெறப்பட்ட பணம்",
            "అందుకున్న డబ్బు", "ಸ್ವೀಕರಿಸಿದ ಹಣ",
            "ലഭിച്ച പണം", "ਪ੍ਰਾਪਤ ਹੋਏ ਪੈਸੇ",
            "وصول شدہ رقم", "ପ୍ରାପ୍ତ ଟଙ୍କା"
        ),

        "money_sent" to arrayOf(
            "Money Sent", "भेजा गया धन", "पाठवलेले पैसे",
            "મોકલેલ નાણાં", "পাঠানো অর্থ", "அனுப்பிய பணம்",
            "పంపిన డబ్బు", "ಕಳುಹಿಸಿದ ಹಣ",
            "അയച്ച പണം", "ਭੇਜੇ ਗਏ ਪੈਸੇ",
            "بھیجی گئی رقم", "ପଠାଯାଇଥିବା ଟଙ୍କା"
        ),

        "recent_transactions" to arrayOf(
            "Recent Transactions", "हाल के लेनदेन",
            "अलीकडील व्यवहार", "તાજેતરના વ્યવહારો",
            "সাম্প্রতিক লেনদেন", "சமீபத்திய பரிவர்த்தனைகள்",
            "ఇటీవలి లావాదేవీలు", "ಇತ್ತೀಚಿನ ವಹಿವಾಟುಗಳು",
            "സമീപകാല ഇടപാടുകൾ", "ਹਾਲੀਆ ਲੈਣ-ਦੇਣ",
            "حالیہ لین دین", "ସାମ୍ପ୍ରତିକ କାରବାର"
        ),

        "refresh" to arrayOf(
            "Refresh App", "ऐप रीफ्रेश करें", "ॲप रिफ्रेश करा",
            "એપ રિફ્રેશ કરો", "অ্যাপ রিফ্রেশ করুন",
            "செயலியைப் புதுப்பிக்கவும்", "యాప్ రిఫ్రెష్ చేయండి",
            "ಆ್ಯಪ್ ರಿಫ್ರೆಶ್ ಮಾಡಿ", "ആപ്പ് പുതുക്കുക",
            "ਐਪ ਰਿਫ੍ਰੈਸ਼ ਕਰੋ", "ایپ ریفریش کریں",
            "ଆପ୍ ରିଫ୍ରେଶ୍ କରନ୍ତୁ"
        ),

        "incoming_sound" to arrayOf(
            "Incoming Payment Sound", "पैसे आने की आवाज",
            "पैसे मिळाल्याचा आवाज", "પૈસા મળ્યાનો અવાજ",
            "টাকা আসার শব্দ", "பணம் வந்ததற்கான ஒலி",
            "డబ్బు వచ్చిన శబ్దం", "ಹಣ ಬಂದ ಶಬ್ದ",
            "പണം ലഭിച്ച ശബ്ദം", "ਪੈਸੇ ਆਉਣ ਦੀ ਆਵਾਜ਼",
            "رقم موصول ہونے کی آواز", "ଟଙ୍କା ଆସିବା ଶବ୍ଦ"
        ),

        "outgoing_sound" to arrayOf(
            "Outgoing Payment Sound", "पैसे भेजने की आवाज",
            "पैसे पाठवल्याचा आवाज", "પૈસા મોકલ્યાનો અવાજ",
            "টাকা পাঠানোর শব্দ", "பணம் அனுப்பியதற்கான ஒலி",
            "డబ్బు పంపిన శబ్దం", "ಹಣ ಕಳುಹಿಸಿದ ಶಬ್ದ",
            "പണം അയച്ച ശബ്ദം", "ਪੈਸੇ ਭੇਜਣ ਦੀ ਆਵਾਜ਼",
            "رقم بھیجنے کی آواز", "ଟଙ୍କା ପଠାଇବା ଶବ୍ଦ"
        ),

        "payment_monitoring" to arrayOf(
            "Payment Monitoring Active", "भुगतान निगरानी चालू है",
            "पेमेंट मॉनिटरिंग सुरू आहे", "ચુકવણી મોનિટરિંગ ચાલુ છે",
            "পেমেন্ট পর্যবেক্ষণ চালু আছে", "பணம் கண்காணிப்பு இயங்குகிறது",
            "చెల్లింపుల పర్యవేక్షణ ప్రారంభమైంది",
            "ಪಾವತಿ ಮೇಲ್ವಿಚಾರಣೆ ಸಕ್ರಿಯವಾಗಿದೆ",
            "പേയ്മെന്റ് നിരീക്ഷണം സജീവമാണ്",
            "ਭੁਗਤਾਨ ਨਿਗਰਾਨੀ ਚਾਲੂ ਹੈ",
            "ادائیگی کی نگرانی فعال ہے",
            "ପେମେଣ୍ଟ ନିରୀକ୍ଷଣ ସକ୍ରିୟ ଅଛି"
        )
    )

    val index = when (lang) {
        "en" -> 0
        "hi" -> 1
        "mr" -> 2
        "gu" -> 3
        "bn" -> 4
        "ta" -> 5
        "te" -> 6
        "kn" -> 7
        "ml" -> 8
        "pa" -> 9
        "ur" -> 10
        "or" -> 11
        else -> 0
    }

    return translations[key]?.get(index) ?: key
}

    private lateinit var historyLayout: LinearLayout
    private lateinit var statusText: TextView
    private lateinit var totalText: TextView
    private lateinit var receivedText: TextView
    private lateinit var sentText: TextView
    private lateinit var todayReceivedText: TextView
    private lateinit var todaySentText: TextView
    private lateinit var countText: TextView

    private val prefs by lazy {
        getSharedPreferences("PayAlertAI", MODE_PRIVATE)
    }

    private val navy = Color.rgb(12, 25, 55)
    private val blue = Color.rgb(45, 110, 245)
    private val green = Color.rgb(20, 190, 125)
    private val red = Color.rgb(245, 85, 95)
    private val pageBackground = Color.rgb(242, 246, 252)
    private val darkText = Color.rgb(25, 40, 70)
    private val mutedText = Color.rgb(125, 140, 165)

    private var showingSettings = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = navy
        window.navigationBarColor = navy

        createDashboard()
    }

    override fun onResume() {
        super.onResume()

        if (!showingSettings) {
            updateDashboard()
        }
    }

    // ==============================
    // MAIN DASHBOARD
    // ==============================

    private fun createDashboard() {

        showingSettings = false

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(pageBackground)
        }

        val scroll = ScrollView(this)

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(30))
        }

        // HEADER

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(25), dp(22), dp(25))
            background = gradient(navy, Color.rgb(35, 75, 145), 25)
            elevation = dp(5).toFloat()
        }

        val brandRow = horizontalRow()

        brandRow.addView(
            label("PAYALERT AI", 25f, Color.WHITE, true),
            LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f
            )
        )

        val version = label("VERSION 1.0", 10f, Color.WHITE, true)
        version.background = rounded(
            Color.argb(45, 255, 255, 255), 30
        )
        version.setPadding(dp(12), dp(7), dp(12), dp(7))

        brandRow.addView(version)
        header.addView(brandRow)

        header.addView(
            label(
                "SMART UPI PAYMENT ASSISTANT",
                11f,
                Color.rgb(190, 210, 245),
                true
            ).apply {
                setPadding(0, dp(7), 0, 0)
            }
        )

        header.addView(
            label(
                "Your Money.\nYour Alerts.",
                28f,
                Color.WHITE,
                true
            ).apply {
                setPadding(0, dp(24), 0, dp(8))
            }
        )

        header.addView(
            label(
                "Track your payments in one place.",
                13f,
                Color.rgb(215, 225, 245)
            )
        )

        content.addView(header)

        // DASHBOARD ACTIONS

        content.addView(sectionTitle("Dashboard Actions"))

        val actionRow = horizontalRow()

        val refreshAppButton = actionButton(
            "↻ REFRESH APP",
            blue
        )

        refreshAppButton.setOnClickListener {
            recreate()

            Toast.makeText(
                this,
                "App refreshed",
                Toast.LENGTH_SHORT
            ).show()
        }

        val settingsButton = actionButton(
            "⚙ SETTINGS",
            navy
        )

        settingsButton.setOnClickListener {
            createSettingsScreen()
        }

        addWeightedCard(actionRow, refreshAppButton)
        addWeightedCard(actionRow, settingsButton)

        content.addView(actionRow)
        // REPORTS & ANALYTICS BUTTON

val reportsButton = actionButton(
    "📊 REPORTS & ANALYTICS",
    Color.rgb(20, 145, 115)
)

reportsButton.setOnClickListener {
    createReportsScreen()
}

content.addView(reportsButton)

        // MONITORING STATUS

        content.addView(sectionTitle("Monitoring Status"))

        val statusCard = card()
        val statusRow = horizontalRow()

        statusRow.addView(
            label("●", 22f, green, true)
        )

        statusText = label(
            "Checking notification access...",
            14f,
            darkText,
            true
        )

        statusText.setPadding(dp(10), 0, 0, 0)

        statusRow.addView(
            statusText,
            LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f
            )
        )

        statusCard.addView(statusRow)

        val accessButton = actionButton(
            "ENABLE / CHECK NOTIFICATION ACCESS",
            blue
        )

        accessButton.setOnClickListener {
            startActivity(
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            )
        }

        statusCard.addView(accessButton)
        content.addView(statusCard)

        // PAYMENT OVERVIEW

        content.addView(sectionTitle("Payment Overview"))

        val totalCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(22), dp(22), dp(22))
            background = gradient(
                Color.rgb(30, 75, 165),
                Color.rgb(65, 115, 230),
                22
            )
            elevation = dp(4).toFloat()
        }

        totalCard.addView(
            label(
                "TOTAL PAYMENT VOLUME",
                12f,
                Color.rgb(220, 232, 255),
                true
            )
        )

        totalText = label("₹0.00", 34f, Color.WHITE, true)
        totalText.setPadding(0, dp(10), 0, dp(8))

        totalCard.addView(totalText)

        totalCard.addView(
            label(
                "Combined incoming and outgoing payments",
                11f,
                Color.rgb(220, 232, 255)
            )
        )

        content.addView(totalCard)

        // RECEIVED AND SENT

        val statsRow = horizontalRow()

        val receivedCard = smallCard()
        receivedCard.addView(
            label("↓ MONEY RECEIVED", 11f, mutedText, true)
        )

        receivedText = label("₹0.00", 22f, green, true)
        receivedText.setPadding(0, dp(10), 0, 0)
        receivedCard.addView(receivedText)

        val sentCard = smallCard()
        sentCard.addView(
            label("↑ MONEY SENT", 11f, mutedText, true)
        )

        sentText = label("₹0.00", 22f, red, true)
        sentText.setPadding(0, dp(10), 0, 0)
        sentCard.addView(sentText)

        addWeightedCard(statsRow, receivedCard)
        addWeightedCard(statsRow, sentCard)

        content.addView(statsRow)

        // TODAY'S ACTIVITY

        content.addView(sectionTitle("Today's Activity"))

        val todayRow = horizontalRow()

        val todayReceivedCard = smallCard()
        todayReceivedCard.addView(
            label("TODAY RECEIVED", 10f, mutedText, true)
        )

        todayReceivedText = label("₹0.00", 19f, green, true)
        todayReceivedText.setPadding(0, dp(9), 0, 0)
        todayReceivedCard.addView(todayReceivedText)

        val todaySentCard = smallCard()
        todaySentCard.addView(
            label("TODAY SENT", 10f, mutedText, true)
        )

        todaySentText = label("₹0.00", 19f, red, true)
        todaySentText.setPadding(0, dp(9), 0, 0)
        todaySentCard.addView(todaySentText)

        addWeightedCard(todayRow, todayReceivedCard)
        addWeightedCard(todayRow, todaySentCard)

        content.addView(todayRow)

        // TRANSACTION COUNT

        val countCard = card()
        val countRow = horizontalRow()

        countRow.addView(
            label("TOTAL TRANSACTIONS", 12f, mutedText, true),
            LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f
            )
        )

        countText = label("0", 23f, blue, true)

        countRow.addView(countText)
        countCard.addView(countRow)
        content.addView(countCard)

        // RECENT TRANSACTIONS

        content.addView(sectionTitle("Recent Transactions"))

        val historyHeader = horizontalRow()

        historyHeader.addView(
            label("Your latest payment activity", 12f, mutedText),
            LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f
            )
        )

        val refreshButton = actionButton("↻ REFRESH", blue)

        refreshButton.setOnClickListener {
            updateDashboard()

            Toast.makeText(
                this,
                "Payment History Updated",
                Toast.LENGTH_SHORT
            ).show()
        }

        historyHeader.addView(refreshButton)
        content.addView(historyHeader)

        historyLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        content.addView(historyLayout)

        // CLEAR HISTORY

        val clearButton = actionButton(
            "CLEAR PAYMENT HISTORY",
            Color.rgb(190, 55, 65)
        )

        clearButton.setOnClickListener {

            AlertDialog.Builder(this)
                .setTitle("Clear Payment History")
                .setMessage(
                    "Are you sure you want to delete all saved payment records?"
                )
                .setPositiveButton("Delete") { _, _ ->

                    prefs.edit()
                        .remove("payments")
                        .apply()

                    updateDashboard()

                    Toast.makeText(
                        this,
                        "Payment history cleared",
                        Toast.LENGTH_SHORT
                    ).show()
                }
                .setNegativeButton("Cancel", null)
                .show()
        }

        content.addView(clearButton)

        // FOOTER

        val footer = label(
            "PAYALERT AI",
            14f,
            navy,
            true
        )

        footer.gravity = Gravity.CENTER
        footer.setPadding(0, dp(25), 0, dp(5))

        content.addView(footer)

        val footerSubtitle = label(
            "SMART PAYMENT MONITORING",
            10f,
            mutedText,
            true
        )

        footerSubtitle.gravity = Gravity.CENTER
        content.addView(footerSubtitle)

        scroll.addView(content)

        root.addView(
            scroll,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        setContentView(root)

        updateDashboard()
    }

    // ==============================
    // SETTINGS SCREEN
    // ==============================

    private fun createSettingsScreen() {

        showingSettings = true

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(pageBackground)
            setPadding(dp(18), dp(18), dp(18), dp(25))
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(25), dp(22), dp(25))
            background = gradient(navy, Color.rgb(35, 75, 145), 22)
        }

        header.addView(
            label("PAYALERT AI", 24f, Color.WHITE, true)
        )

        header.addView(
            label(
                "Application Settings",
                13f,
                Color.rgb(215, 225, 245)
            ).apply {
                setPadding(0, dp(8), 0, 0)
            }
        )

        root.addView(header)

        root.addView(sectionTitle("Smart Payment Alerts"))

        val soundCard = card()

        soundCard.addView(
            label(
                "Incoming Payment Sound",
                16f,
                darkText,
                true
            )
        )

        soundCard.addView(
            label(
                "Play an alert when money is received.",
                12f,
                mutedText
            ).apply {
                setPadding(0, dp(5), 0, dp(12))
            }
        )

        val incomingSwitch = Switch(this).apply {
            text = "Incoming Sound"
            textSize = 14f
            setTextColor(darkText)
            isChecked = prefs.getBoolean(
                "incoming_sound_enabled",
                true
            )
        }

        incomingSwitch.setOnCheckedChangeListener { _, checked ->
            prefs.edit()
                .putBoolean("incoming_sound_enabled", checked)
                .apply()
        }

        soundCard.addView(incomingSwitch)

        val divider = View(this).apply {
            setBackgroundColor(Color.rgb(225, 230, 240))
        }

        val dividerParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            dp(1)
        )

        dividerParams.setMargins(0, dp(15), 0, dp(15))
        soundCard.addView(divider, dividerParams)

        soundCard.addView(
            label(
                "Outgoing Payment Sound",
                16f,
                darkText,
                true
            )
        )

        soundCard.addView(
            label(
                "Play an alert when money is sent.",
                12f,
                mutedText
            ).apply {
                setPadding(0, dp(5), 0, dp(12))
            }
        )

        val outgoingSwitch = Switch(this).apply {
            text = "Outgoing Sound"
            textSize = 14f
            setTextColor(darkText)
            isChecked = prefs.getBoolean(
                "outgoing_sound_enabled",
                true
            )
        }

        outgoingSwitch.setOnCheckedChangeListener { _, checked ->
            prefs.edit()
                .putBoolean("outgoing_sound_enabled", checked)
                .apply()
        }

        soundCard.addView(outgoingSwitch)

        root.addView(soundCard)
        // ==============================
// APP LANGUAGE SELECTOR
// ==============================

root.addView(sectionTitle("App Language"))

val languageCard = card()

languageCard.addView(
    label(
        "Choose Your Preferred Language",
        15f,
        darkText,
        true
    )
)

val languages = arrayOf(
    "English",
    "हिंदी",
    "मराठी",
    "ગુજરાતી",
    "বাংলা",
    "தமிழ்",
    "తెలుగు",
    "ಕನ್ನಡ",
    "മലയാളം",
    "ਪੰਜਾਬੀ",
    "اردو",
    "ଓଡ଼ିଆ"
)

val languageCodes = arrayOf(
    "en", "hi", "mr", "gu", "bn", "ta",
    "te", "kn", "ml", "pa", "ur", "or"
)

val savedLanguage = prefs.getString(
    "app_language",
    "en"
) ?: "en"

val languageSpinner = Spinner(this)

languageSpinner.adapter = ArrayAdapter(
    this,
    android.R.layout.simple_spinner_dropdown_item,
    languages
)

val selectedIndex = languageCodes.indexOf(savedLanguage)
    .coerceAtLeast(0)

languageSpinner.setSelection(selectedIndex)

languageCard.addView(languageSpinner)

languageSpinner.onItemSelectedListener =
    object : android.widget.AdapterView.OnItemSelectedListener {

        override fun onItemSelected(
            parent: android.widget.AdapterView<*>?,
            view: View?,
            position: Int,
            id: Long
        ) {
            prefs.edit()
                .putString(
                    "app_language",
                    languageCodes[position]
                )
                .apply()
        }

        override fun onNothingSelected(
            parent: android.widget.AdapterView<*>?
        ) {}
    }

root.addView(languageCard)

        root.addView(sectionTitle("Monitoring"))

        val monitoringCard = card()

        monitoringCard.addView(
            label(
                "Payment monitoring uses Android Notification Access.",
                13f,
                darkText
            )
        )

        val accessButton = actionButton(
            "OPEN NOTIFICATION ACCESS",
            blue
        )

        accessButton.setOnClickListener {
            startActivity(
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            )
        }

        monitoringCard.addView(accessButton)
        root.addView(monitoringCard)

        root.addView(sectionTitle("App Information"))

        val infoCard = card()

        infoCard.addView(
            label(
                "PayAlert AI Version 1.0",
                14f,
                darkText,
                true
            )
        )

        infoCard.addView(
            label(
                "Your payment records and sound preferences are stored locally on this device.",
                12f,
                mutedText
            ).apply {
                setPadding(0, dp(7), 0, 0)
            }
        )

        root.addView(infoCard)

        val backButton = actionButton(
            "← BACK TO DASHBOARD",
            navy
        )

        backButton.setOnClickListener {
            createDashboard()
        }

        root.addView(backButton)

        setContentView(root)
    }

    // ==============================
    // DASHBOARD DATA
    // ==============================

    private fun updateDashboard() {

        if (!::historyLayout.isInitialized) return

        val enabled = Settings.Secure.getString(
            contentResolver,
            "enabled_notification_listeners"
        )?.contains(packageName) == true

        statusText.text = if (enabled) {
            "PAYMENT MONITORING ACTIVE"
        } else {
            "NOTIFICATION ACCESS REQUIRED"
        }

        statusText.setTextColor(
            if (enabled) green else red
        )

        val payments = JSONArray(
            prefs.getString("payments", "[]") ?: "[]"
        )

        var total = 0.0
        var received = 0.0
        var sent = 0.0
        var todayReceived = 0.0
        var todaySent = 0.0
        var count = 0

        val today = SimpleDateFormat(
            "dd-MM-yyyy",
            Locale.getDefault()
        ).format(Date())

        historyLayout.removeAllViews()

        for (i in 0 until payments.length()) {

            val item = payments.optJSONObject(i) ?: continue

            val amount = item.optString("amount", "0")
                .replace(",", "")
                .toDoubleOrNull() ?: 0.0

            val type = item.optString("type")
            val date = item.optString("date")

            total += amount
            count++

            if (type == "INCOMING") {

                received += amount

                if (date.startsWith(today)) {
                    todayReceived += amount
                }

            } else if (type == "OUTGOING") {

                sent += amount

                if (date.startsWith(today)) {
                    todaySent += amount
                }
            }
        }

        totalText.text = currency(total)
        receivedText.text = currency(received)
        sentText.text = currency(sent)

        todayReceivedText.text = currency(todayReceived)
        todaySentText.text = currency(todaySent)

        countText.text = count.toString()

        if (payments.length() == 0) {

            val emptyCard = card()

            val emptyTitle = label(
                "No Transactions Yet",
                17f,
                darkText,
                true
            )

            emptyTitle.gravity = Gravity.CENTER

            val emptyMessage = label(
                "Your detected payment transactions will appear here.",
                12f,
                mutedText
            )

            emptyMessage.gravity = Gravity.CENTER
            emptyMessage.setPadding(0, dp(9), 0, 0)

            emptyCard.addView(emptyTitle)
            emptyCard.addView(emptyMessage)

            historyLayout.addView(emptyCard)
        }

        // TRANSACTION LIST

        for (i in payments.length() - 1 downTo 0) {

            val item = payments.optJSONObject(i) ?: continue

            val type = item.optString("type")
            val app = item.optString("app", "Payment App")
            val amount = item.optString("amount", "0")
            val date = item.optString("date", "")
            val reference = item.optString("reference", "")

            val incoming = type == "INCOMING"

            val transactionCard = card()
            val row = horizontalRow()

            val icon = TextView(this).apply {
                text = if (incoming) "↓" else "↑"
                textSize = 25f
                gravity = Gravity.CENTER
                setTypeface(null, Typeface.BOLD)

                setTextColor(if (incoming) green else red)

                background = rounded(
                    if (incoming) {
                        Color.rgb(225, 248, 238)
                    } else {
                        Color.rgb(255, 232, 234)
                    },
                    50
                )
            }

            row.addView(
                icon,
                LinearLayout.LayoutParams(dp(48), dp(48))
            )

            val details = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), 0, dp(5), 0)
            }

            details.addView(
                label(app, 15f, darkText, true)
            )

            details.addView(
                label(
                    if (incoming) "Money Received" else "Money Sent",
                    11f,
                    mutedText
                )
            )

            details.addView(
                label(date, 10f, mutedText)
            )

            if (reference.isNotBlank()) {
                details.addView(
                    label(
                        "Reference: $reference",
                        10f,
                        mutedText
                    )
                )
            }

            row.addView(
                details,
                LinearLayout.LayoutParams(
                    0,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    1f
                )
            )

            val amountText = label(
                (if (incoming) "+" else "-") + "₹" + amount,
                15f,
                if (incoming) green else red,
                true
            )

            row.addView(amountText)

            transactionCard.addView(row)
            historyLayout.addView(transactionCard)
        }
    }

// ==============================
// REPORTS & ANALYTICS
// ==============================

private fun createReportsScreen() {

    showingSettings = true

    val root = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundColor(pageBackground)
        setPadding(dp(18), dp(18), dp(18), dp(25))
    }

    val scroll = ScrollView(this)

    val content = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
    }

    val header = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(22), dp(25), dp(22), dp(25))
        background = gradient(navy, blue, 22)
    }

    header.addView(
        label("PAYALERT AI", 24f, Color.WHITE, true)
    )

    header.addView(
        label(
            "Reports & Analytics",
            16f,
            Color.WHITE,
            true
        ).apply {
            setPadding(0, dp(8), 0, 0)
        }
    )

    content.addView(header)

    val payments = JSONArray(
        prefs.getString("payments", "[]") ?: "[]"
    )

    val dateFormat = SimpleDateFormat(
        "dd-MM-yyyy hh:mm a",
        Locale.getDefault()
    )

    val calendar = java.util.Calendar.getInstance()

    val todayStart = java.util.Calendar.getInstance().apply {
        set(
            java.util.Calendar.HOUR_OF_DAY,
            0
        )
        set(java.util.Calendar.MINUTE, 0)
        set(java.util.Calendar.SECOND, 0)
        set(java.util.Calendar.MILLISECOND, 0)
    }.timeInMillis

    val weekStart = java.util.Calendar.getInstance().apply {
        firstDayOfWeek = java.util.Calendar.MONDAY
        set(
            java.util.Calendar.DAY_OF_WEEK,
            java.util.Calendar.MONDAY
        )
        set(
            java.util.Calendar.HOUR_OF_DAY,
            0
        )
        set(java.util.Calendar.MINUTE, 0)
        set(java.util.Calendar.SECOND, 0)
        set(java.util.Calendar.MILLISECOND, 0)
    }.timeInMillis

    val monthStart = java.util.Calendar.getInstance().apply {
        set(java.util.Calendar.DAY_OF_MONTH, 1)
        set(java.util.Calendar.HOUR_OF_DAY, 0)
        set(java.util.Calendar.MINUTE, 0)
        set(java.util.Calendar.SECOND, 0)
        set(java.util.Calendar.MILLISECOND, 0)
    }.timeInMillis

    var dailyReceived = 0.0
    var dailySent = 0.0

    var weeklyReceived = 0.0
    var weeklySent = 0.0

    var monthlyReceived = 0.0
    var monthlySent = 0.0

    var dailyCount = 0
    var weeklyCount = 0
    var monthlyCount = 0

    for (i in 0 until payments.length()) {

        val item = payments.optJSONObject(i) ?: continue

        val amount = item.optString("amount", "0")
            .replace(",", "")
            .toDoubleOrNull() ?: continue

        val type = item.optString("type")
        val date = item.optString("date")

        val transactionTime = try {
            dateFormat.parse(date)?.time
        } catch (_: Exception) {
            null
        } ?: continue

        val incoming = type == "INCOMING"
        val outgoing = type == "OUTGOING"

        if (!incoming && !outgoing) continue

        if (transactionTime >= todayStart) {

            dailyCount++

            if (incoming) dailyReceived += amount
            if (outgoing) dailySent += amount
        }

        if (transactionTime >= weekStart) {

            weeklyCount++

            if (incoming) weeklyReceived += amount
            if (outgoing) weeklySent += amount
        }

        if (transactionTime >= monthStart) {

            monthlyCount++

            if (incoming) monthlyReceived += amount
            if (outgoing) monthlySent += amount
        }
    }

    // TODAY REPORT

    content.addView(sectionTitle("Daily Report"))

    addReportCard(
        content,
        "Today's Received",
        dailyReceived,
        green
    )

    addReportCard(
        content,
        "Today's Sent",
        dailySent,
        red
    )

    content.addView(
        reportCountCard("Today's Transactions", dailyCount)
    )

    // WEEKLY REPORT

    content.addView(sectionTitle("Weekly Report"))

    addReportCard(
        content,
        "This Week Received",
        weeklyReceived,
        green
    )

    addReportCard(
        content,
        "This Week Sent",
        weeklySent,
        red
    )

    content.addView(
        reportCountCard("Weekly Transactions", weeklyCount)
    )

    // MONTHLY REPORT

    content.addView(sectionTitle("Monthly Report"))

    addReportCard(
        content,
        "This Month Received",
        monthlyReceived,
        green
    )

    addReportCard(
        content,
        "This Month Sent",
        monthlySent,
        red
    )

    content.addView(
        reportCountCard("Monthly Transactions", monthlyCount)
    )

    // CREDIT / DEBIT SUMMARY

    content.addView(sectionTitle("Credit vs Debit"))

    val summaryCard = card()

    summaryCard.addView(
        label(
            "Daily Payment Summary",
            15f,
            darkText,
            true
        )
    )

    val dailyTotal = dailyReceived + dailySent

    val creditPercent = if (dailyTotal > 0) {
        (dailyReceived / dailyTotal * 100).toInt()
    } else 0

    val debitPercent = if (dailyTotal > 0) {
        (dailySent / dailyTotal * 100).toInt()
    } else 0

    summaryCard.addView(
        label(
            "Received: $creditPercent%",
            13f,
            green,
            true
        ).apply {
            setPadding(0, dp(15), 0, dp(5))
        }
    )

    summaryCard.addView(
        label(
            "Sent: $debitPercent%",
            13f,
            red,
            true
        )
    )

    content.addView(summaryCard)

    // EMPTY DATA MESSAGE

    if (payments.length() == 0) {

        val emptyCard = card()

        emptyCard.addView(
            label(
                "No Reports Available Yet",
                16f,
                darkText,
                true
            )
        )

        emptyCard.addView(
            label(
                "Reports will update automatically when payment transactions are detected.",
                12f,
                mutedText
            ).apply {
                setPadding(0, dp(8), 0, 0)
            }
        )

        content.addView(emptyCard)
    }

    // BACK BUTTON

    val backButton = actionButton(
        "← BACK TO DASHBOARD",
        navy
    )

    backButton.setOnClickListener {
        createDashboard()
    }

    content.addView(backButton)

    scroll.addView(content)

    root.addView(
        scroll,
        LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
    )

    setContentView(root)
}


// REPORT AMOUNT CARD

private fun addReportCard(
    parent: LinearLayout,
    title: String,
    amount: Double,
    color: Int
) {

    val reportCard = card()

    reportCard.addView(
        label(title, 12f, mutedText, true)
    )

    reportCard.addView(
        label(
            currency(amount),
            23f,
            color,
            true
        ).apply {
            setPadding(0, dp(8), 0, 0)
        }
    )

    parent.addView(reportCard)
}


// REPORT TRANSACTION COUNT

private fun reportCountCard(
    title: String,
    count: Int
): LinearLayout {

    val reportCard = card()

    val row = horizontalRow()

    row.addView(
        label(
            title,
            13f,
            mutedText,
            true
        ),
        LinearLayout.LayoutParams(
            0,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            1f
        )
    )

    row.addView(
        label(
            count.toString(),
            22f,
            blue,
            true
        )
    )

    reportCard.addView(row)

    return reportCard
}
    
    // ==============================
    // UI HELPERS
    // ==============================

    private fun label(
        textValue: String,
        size: Float,
        color: Int,
        bold: Boolean = false
    ): TextView {

        return TextView(this).apply {
            text = textValue
            textSize = size
            setTextColor(color)

            if (bold) {
                setTypeface(null, Typeface.BOLD)
            }
        }
    }

    private fun sectionTitle(textValue: String): TextView {

        return label(
            textValue,
            19f,
            darkText,
            true
        ).apply {
            setPadding(dp(2), dp(23), dp(2), dp(10))
        }
    }

    private fun card(): LinearLayout {

        return LinearLayout(this).apply {

            orientation = LinearLayout.VERTICAL

            setPadding(
                dp(17),
                dp(17),
                dp(17),
                dp(17)
            )

            background = rounded(Color.WHITE, 19)
            elevation = dp(2).toFloat()

            val params = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )

            params.setMargins(0, dp(6), 0, dp(9))
            layoutParams = params
        }
    }

    private fun smallCard(): LinearLayout {

        return LinearLayout(this).apply {

            orientation = LinearLayout.VERTICAL

            setPadding(
                dp(14),
                dp(17),
                dp(14),
                dp(17)
            )

            background = rounded(Color.WHITE, 18)
            elevation = dp(2).toFloat()

            layoutParams = LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f
            )
        }
    }

    private fun horizontalRow(): LinearLayout {

        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
    }

    private fun addWeightedCard(
        row: LinearLayout,
        view: View
    ) {

        val params = LinearLayout.LayoutParams(
            0,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            1f
        )

        params.setMargins(dp(4), 0, dp(4), 0)

        row.addView(view, params)
    }

    private fun actionButton(
        textValue: String,
        color: Int
    ): TextView {

        return TextView(this).apply {

            text = textValue
            textSize = 11f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER

            setPadding(
                dp(13),
                dp(12),
                dp(13),
                dp(12)
            )

            background = rounded(color, 12)

            isClickable = true
            isFocusable = true
        }
    }

    private fun rounded(
        color: Int,
        radius: Int
    ): GradientDrawable {

        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
        }
    }

    private fun gradient(
        startColor: Int,
        endColor: Int,
        radius: Int
    ): GradientDrawable {

        return GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(startColor, endColor)
        ).apply {
            cornerRadius = dp(radius).toFloat()
        }
    }

    private fun currency(value: Double): String {

        return "₹" + String.format(
            Locale.US,
            "%,.2f",
            value
        )
    }

    private fun dp(value: Int): Int {

        return (value * resources.displayMetrics.density).toInt()
    }

    @Deprecated("Deprecated in Android")
    override fun onBackPressed() {

        if (showingSettings) {
            createDashboard()
        } else {
            super.onBackPressed()
        }
    }
}
