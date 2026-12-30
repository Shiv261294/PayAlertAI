package com.payalert.ai

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.graphics.Color
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {

    private lateinit var historyLayout: LinearLayout
    private lateinit var statusText: TextView

    private val prefs by lazy {
        getSharedPreferences("PayAlertAI", MODE_PRIVATE)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        createDashboard()
    }

    override fun onResume() {
        super.onResume()
        updateStatus()
        loadHistory()
    }

    private fun createDashboard() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 24, 20, 20)
            setBackgroundColor(Color.rgb(245, 247, 250))
        }

        val title = TextView(this).apply {
            text = "PayAlert AI"
            textSize = 28f
            setTextColor(Color.rgb(20, 55, 100))
            gravity = Gravity.CENTER
        }

        val subtitle = TextView(this).apply {
            text = "Smart UPI Payment Alerts"
            textSize = 14f
            setTextColor(Color.DKGRAY)
            gravity = Gravity.CENTER
        }

        statusText = TextView(this).apply {
            textSize = 16f
            setPadding(12, 20, 12, 20)
            gravity = Gravity.CENTER
        }

        val permissionButton = Button(this).apply {
            text = "Enable Notification Access"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
        }

        val refreshButton = Button(this).apply {
            text = "Refresh Payment History"
            setOnClickListener { loadHistory() }
        }

        val clearButton = Button(this).apply {
            text = "Clear Payment History"
            setOnClickListener {
                android.app.AlertDialog.Builder(this@MainActivity)
                    .setTitle("Clear History")
                    .setMessage("Are you sure you want to delete all payment records?")
                    .setPositiveButton("Clear") { _, _ ->
                        prefs.edit().remove("payments").apply()
                        loadHistory()
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            }
        }

        val heading = TextView(this).apply {
            text = "Payment History"
            textSize = 21f
            setTextColor(Color.BLACK)
            setPadding(0, 20, 0, 12)
        }

        historyLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val scroll = ScrollView(this)
        scroll.addView(historyLayout)

        root.addView(title)
        root.addView(subtitle)
        root.addView(statusText)
        root.addView(permissionButton)
        root.addView(refreshButton)
        root.addView(clearButton)
        root.addView(heading)

        root.addView(
            scroll,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        setContentView(root)
    }

    private fun updateStatus() {
        val enabled = Settings.Secure.getString(
            contentResolver,
            "enabled_notification_listeners"
        )?.contains(packageName) == true

        statusText.text = if (enabled) {
            "🟢 Payment Monitoring Enabled"
        } else {
            "🔴 Notification Access Required"
        }
    }

    private fun loadHistory() {
        if (!::historyLayout.isInitialized) return

        historyLayout.removeAllViews()

        val json = prefs.getString("payments", "[]") ?: "[]"
        val payments = JSONArray(json)

        if (payments.length() == 0) {
            val empty = TextView(this).apply {
                text = "No payment notifications received yet."
                textSize = 15f
                setTextColor(Color.GRAY)
                setPadding(10, 20, 10, 20)
            }
            historyLayout.addView(empty)
            return
        }

        for (i in payments.length() - 1 downTo 0) {
            val item = payments.getJSONObject(i)

            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(16, 14, 16, 14)
                setBackgroundColor(Color.WHITE)
            }

            val amount = TextView(this).apply {
                text = "₹${item.optString("amount")}"
                textSize = 23f
                setTextColor(Color.rgb(20, 130, 70))
            }

            val details = TextView(this).apply {
                text = "${item.optString("type")} • ${item.optString("app")}\n" +
                    item.optString("date")
                textSize = 14f
                setTextColor(Color.DKGRAY)
            }

            card.addView(amount)
            card.addView(details)

            val params = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            params.setMargins(0, 0, 0, 12)
            historyLayout.addView(card, params)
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
