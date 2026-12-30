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
