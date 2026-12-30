package com.payalert.ai

import android.app.Activity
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
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {

    private lateinit var root: LinearLayout
    private lateinit var historyLayout: LinearLayout
    private lateinit var statusText: TextView
    private lateinit var totalText: TextView
    private lateinit var receivedText: TextView
    private lateinit var sentText: TextView

    private val prefs by lazy {
        getSharedPreferences("PayAlertAI", MODE_PRIVATE)
    }

    private val navy = Color.rgb(15, 35, 75)
    private val blue = Color.rgb(35, 100, 220)
    private val green = Color.rgb(20, 160, 100)
    private val pageBackground = Color.rgb(243, 246, 251)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        createDashboard()
    }

    override fun onResume() {
        super.onResume()
        updateDashboard()
    }

    private fun createDashboard() {

        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(pageBackground)
        }

        val scroll = ScrollView(this)

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 20, 18, 25)
        }

        // HEADER

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 25, 22, 25)
            background = rounded(navy, 22)
        }

        header.addView(label("PAYALERT AI", 27f, Color.WHITE, true))
        header.addView(label("Smart UPI Payment Assistant", 14f, Color.LTGRAY))

        val welcome = label(
            "Your Money. Your Alerts.",
            17f,
            Color.WHITE,
            true
        )
        welcome.setPadding(0, 22, 0, 0)
        header.addView(welcome)

        content.addView(header)

        // MONITORING STATUS

        val statusCard = card()

        statusText = label("Checking notification access...", 16f, navy, true)
        statusCard.addView(statusText)

        val accessButton = Button(this).apply {
            text = "ENABLE NOTIFICATION ACCESS"
            setOnClickListener {
                startActivity(
                    Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                )
            }
        }

        statusCard.addView(accessButton)
        content.addView(statusCard)

        // STATISTICS

        content.addView(
            sectionTitle("Payment Overview")
        )

        val totalCard = card()
        totalText = label("₹0.00", 27f, navy, true)
        totalCard.addView(label("TOTAL PAYMENTS", 12f, Color.GRAY, true))
        totalCard.addView(totalText)
        content.addView(totalCard)

        val statsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        val receivedCard = smallCard()
        receivedText = label("₹0.00", 21f, green, true)
        receivedCard.addView(label("MONEY RECEIVED", 11f, Color.GRAY, true))
        receivedCard.addView(receivedText)

        val sentCard = smallCard()
        sentText = label("₹0.00", 21f, blue, true)
        sentCard.addView(label("MONEY SENT", 11f, Color.GRAY, true))
        sentCard.addView(sentText)

        statsRow.addView(
            receivedCard,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )

        val gap = View(this)
        statsRow.addView(
            gap,
            LinearLayout.LayoutParams(10, 1)
        )

        statsRow.addView(
            sentCard,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )

        content.addView(statsRow)

        // HISTORY

        content.addView(sectionTitle("Recent Transactions"))

        val refreshButton = Button(this).apply {
            text = "REFRESH HISTORY"
            setOnClickListener { updateDashboard() }
        }

        content.addView(refreshButton)

        historyLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        content.addView(historyLayout)

        // CLEAR HISTORY

        val clearButton = Button(this).apply {
            text = "CLEAR PAYMENT HISTORY"
            setTextColor(Color.RED)

            setOnClickListener {
                android.app.AlertDialog.Builder(this@MainActivity)
                    .setTitle("Clear History")
                    .setMessage("Delete all saved payment records?")
                    .setPositiveButton("Delete") { _, _ ->
                        prefs.edit()
                            .remove("payments")
                            .remove("last_notification_key")
                            .apply()

                        updateDashboard()
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            }
        }

        content.addView(clearButton)

        val footer = label(
            "PAYALERT AI • VERSION 1.0",
            12f,
            Color.GRAY
        )

        footer.gravity = Gravity.CENTER
        footer.setPadding(0, 20, 0, 10)

        content.addView(footer)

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

    private fun updateDashboard() {

        if (!::historyLayout.isInitialized) return

        val enabled = Settings.Secure.getString(
            contentResolver,
            "enabled_notification_listeners"
        )?.contains(packageName) == true

        statusText.text = if (enabled) {
            "●  PAYMENT MONITORING ACTIVE"
        } else {
            "●  NOTIFICATION ACCESS REQUIRED"
        }

        statusText.setTextColor(
            if (enabled) green else Color.RED
        )

        val payments = JSONArray(
            prefs.getString("payments", "[]") ?: "[]"
        )

        var total = 0.0
        var received = 0.0
        var sent = 0.0

        historyLayout.removeAllViews()

        if (payments.length() == 0) {
            val emptyCard = card()
            emptyCard.addView(
                label(
                    "No transactions yet.\nYour payment alerts will appear here.",
                    15f,
                    Color.GRAY
                )
            )
            historyLayout.addView(emptyCard)
        }

        for (i in 0 until payments.length()) {

            val item = payments.optJSONObject(i) ?: continue

            val amount = item.optString("amount", "0")
                .replace(",", "")
                .toDoubleOrNull() ?: 0.0

            val type = item.optString("type")

            total += amount

            if (type == "INCOMING") {
                received += amount
            } else if (type == "OUTGOING") {
                sent += amount
            }
        }

        totalText.text = currency(total)
        receivedText.text = currency(received)
        sentText.text = currency(sent)

        for (i in payments.length() - 1 downTo 0) {

            val item = payments.optJSONObject(i) ?: continue

            val type = item.optString("type")
            val app = item.optString("app")
            val amount = item.optString("amount")
            val date = item.optString("date")

            val incoming = type == "INCOMING"

            val transactionCard = card()

            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            val icon = TextView(this).apply {
                text = if (incoming) "↓" else "↑"
                textSize = 25f
                gravity = Gravity.CENTER
                setTextColor(if (incoming) green else blue)
                background = rounded(
                    if (incoming) Color.rgb(225, 248, 237)
                    else Color.rgb(230, 239, 255),
                    50
                )
            }

            row.addView(
                icon,
                LinearLayout.LayoutParams(48, 48)
            )

            val details = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(12, 0, 0, 0)
            }

            details.addView(
                label(
                    app,
                    16f,
                    navy,
                    true
                )
            )

            details.addView(
                label(date, 12f, Color.GRAY)
            )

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
                16f,
                if (incoming) green else blue,
                true
            )

            row.addView(amountText)

            transactionCard.addView(row)
            historyLayout.addView(transactionCard)
        }
    }

    private fun currency(value: Double): String {
        return "₹" + String.format(
            Locale.US,
            "%,.2f",
            value
        )
    }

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
        return label(textValue, 20f, navy, true).apply {
            setPadding(2, 22, 2, 10)
        }
    }

    private fun card(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(17, 17, 17, 17)
            background = rounded(Color.WHITE, 18)

            val params = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )

            params.setMargins(0, 7, 0, 9)
            layoutParams = params
        }
    }

    private fun smallCard(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(13, 17, 13, 17)
            background = rounded(Color.WHITE, 18)

            val params = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )

            params.setMargins(0, 7, 0, 9)
            layoutParams = params
        }
    }

    private fun rounded(color: Int, radius: Int): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = radius.toFloat()
        }
    }

    companion object {

        fun savePayment(
            activity: Activity,
            amount: String,
            type: String,
            app: String
        ) {
            val prefs = activity.getSharedPreferences(
                "PayAlertAI",
                MODE_PRIVATE
            )

            val payments = JSONArray(
                prefs.getString("payments", "[]") ?: "[]"
            )

            val record = JSONObject().apply {
                put("amount", amount)
                put("type", type)
                put("app", app)

                put(
                    "date",
                    SimpleDateFormat(
                        "dd-MM-yyyy hh:mm a",
                        Locale.getDefault()
                    ).format(Date())
                )
            }

            payments.put(record)

            prefs.edit()
                .putString("payments", payments.toString())
                .apply()
        }
    }
}
