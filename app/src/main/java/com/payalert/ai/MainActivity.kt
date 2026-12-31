package com.payalert.ai

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.io.OutputStreamWriter
import kotlin.concurrent.thread

class MainActivity : Activity() {

    private val supabaseUrl =
        "https://twdmuluvntdxuvhkopyp.supabase.co"

    private val supabaseAnonKey =
        "sb_publishable_54vGk5z4bpBA6KHt26NERA_X7cX8Cvd"

    private val navy = Color.rgb(12, 22, 48)
    private val blue = Color.rgb(40, 110, 230)
    private val green = Color.rgb(20, 170, 100)
    private val red = Color.rgb(220, 65, 65)
    private val white = Color.WHITE
    private val light = Color.rgb(242, 246, 252)

    private val prefs by lazy {
        getSharedPreferences("PayAlertAI", Context.MODE_PRIVATE)
    }

    private var authAccessToken: String? = null
    private var authRefreshToken: String? = null
    private var authUserId: String? = null
    private var currentUsername = ""

    private var showingAuthScreen = false
    private var showingSettings = false
    private var currentPage = "home"

    private lateinit var root: LinearLayout
    private lateinit var content: LinearLayout

    private val languages = listOf(
        "English", "Hindi", "Marathi", "Gujarati",
        "Bengali", "Tamil", "Telugu", "Kannada",
        "Malayalam", "Punjabi", "Odia", "Urdu"
    )

    private val languageCodes = listOf(
        "en", "hi", "mr", "gu", "bn", "ta",
        "te", "kn", "ml", "pa", "or", "ur"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = navy
        window.navigationBarColor = navy

        if (intent?.data != null) {
            handleAuthCallback(intent.data!!)
            return
        }

        loadAuthSession()

        if (!authAccessToken.isNullOrEmpty()) {
            refreshAuthSession { success, _ ->
                if (success) createDashboard()
                else createAuthScreen()
            }
        } else {
            createAuthScreen()
        }
    }

    // ---------------- SESSION ----------------

    private fun saveAuthSession() {
        prefs.edit()
            .putString("auth_access_token", authAccessToken)
            .putString("auth_refresh_token", authRefreshToken)
            .putString("auth_user_id", authUserId)
            .putString("current_username", currentUsername)
            .apply()
    }

    private fun loadAuthSession() {
        authAccessToken = prefs.getString("auth_access_token", null)
        authRefreshToken = prefs.getString("auth_refresh_token", null)
        authUserId = prefs.getString("auth_user_id", null)
        currentUsername = prefs.getString("current_username", "") ?: ""
    }

    private fun clearAuthSession() {
        authAccessToken = null
        authRefreshToken = null
        authUserId = null
        currentUsername = ""

        prefs.edit()
            .remove("auth_access_token")
            .remove("auth_refresh_token")
            .remove("auth_user_id")
            .remove("current_username")
            .apply()
    }

    private fun refreshAuthSession(callback: (Boolean, String) -> Unit) {
        val refresh = authRefreshToken

        if (refresh.isNullOrEmpty()) {
            callback(false, "Please login again.")
            return
        }

        thread {
            try {
                val result = request(
                    "$supabaseUrl/auth/v1/token?grant_type=refresh_token",
                    "POST",
                    JSONObject().put("refresh_token", refresh).toString(),
                    false
                )

                if (result.optString("access_token").isNotEmpty()) {
                    authAccessToken = result.optString("access_token")
                    authRefreshToken = result.optString("refresh_token")
                    authUserId = result.optJSONObject("user")
                        ?.optString("id", authUserId)

                    saveAuthSession()

                    runOnUiThread {
                        callback(true, "Session refreshed.")
                    }
                } else {
                    clearAuthSession()
                    runOnUiThread {
                        callback(false, "Session expired. Please login.")
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    callback(false, "Network error. Please try again.")
                }
            }
        }
    }

    // ---------------- HTTP ----------------

    private fun request(
        endpoint: String,
        method: String = "GET",
        body: String? = null,
        useUserToken: Boolean = true
    ): JSONObject {

        val connection = URL(endpoint).openConnection() as HttpURLConnection

        connection.requestMethod = method
        connection.connectTimeout = 15000
        connection.readTimeout = 15000
        connection.setRequestProperty("apikey", supabaseAnonKey)
        connection.setRequestProperty("Content-Type", "application/json")
        connection.setRequestProperty("Accept", "application/json")

        val token = if (useUserToken) authAccessToken else null

        connection.setRequestProperty(
            "Authorization",
            "Bearer ${token ?: supabaseAnonKey}"
        )

        if (body != null) {
            connection.doOutput = true
            OutputStreamWriter(connection.outputStream).use {
                it.write(body)
                it.flush()
            }
        }

        val code = connection.responseCode

        val stream = if (code in 200..299) {
            connection.inputStream
        } else {
            connection.errorStream
        }

        val response = stream?.bufferedReader()?.use {
            it.readText()
        } ?: "{}"

        connection.disconnect()

        return try {
            JSONObject(response)
        } catch (_: Exception) {
            JSONObject().put("response", response)
        }
    }

    private fun callEdgeFunction(
        functionName: String,
        data: JSONObject,
        callback: (JSONObject) -> Unit
    ) {
        thread {
            try {
                val result = request(
                    "$supabaseUrl/functions/v1/$functionName",
                    "POST",
                    data.toString(),
                    false
                )

                runOnUiThread {
                    callback(result)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    callback(
                        JSONObject().put(
                            "error",
                            "Network error. Please try again."
                        )
                    )
                }
            }
        }
    }

    // ---------------- AUTH CALLBACK ----------------

    private fun handleAuthCallback(uri: Uri) {
        val fragment = uri.fragment ?: ""

        val values = fragment.split("&").associate {
            val parts = it.split("=", limit = 2)
            parts[0] to (parts.getOrNull(1) ?: "")
        }

        authAccessToken = values["access_token"]
        authRefreshToken = values["refresh_token"]

        if (authAccessToken.isNullOrEmpty()) {
            createAuthScreen()
            toast("Authentication link is invalid or expired.")
            return
        }

        thread {
            try {
                val result = request(
                    "$supabaseUrl/auth/v1/user",
                    "GET",
                    null,
                    true
                )

                authUserId = result.optString("id")
                saveAuthSession()

                runOnUiThread {
                    if (values["type"] == "recovery") {
                        createPasswordResetScreen()
                    } else {
                        createDashboard()
                        toast("Email verification successful.")
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    createAuthScreen()
                    toast("Unable to verify link. Please try again.")
                }
            }
        }
    }

    // ---------------- AUTH SCREEN ----------------

    private fun createAuthScreen() {
        showingAuthScreen = true
        showingSettings = false
        currentPage = "login"

        page()

        heading("PAYALERT AI")
        subtitle("Smart Payment Monitoring")

        addSpace(25)

        button("LOGIN", blue) {
            createLoginForm()
        }

        button("CREATE ACCOUNT", green) {
            createSignupForm()
        }

        button("FORGOT PASSWORD", navy) {
            createForgotPasswordScreen()
        }
    }

    private fun createLoginForm() {
        showingAuthScreen = true
        currentPage = "login"

        page()
        heading("LOGIN")

        val username = input("Username")
        val password = input("Password", true)

        button("LOGIN NOW", blue) {
            val u = username.text.toString().trim()
            val p = password.text.toString()

            if (!u.matches(Regex("^[A-Za-z0-9_]{3,20}$")) ||
                p.isEmpty()
            ) {
                toast("Enter valid username and password.")
                return@button
            }

            loading(true)

            callEdgeFunction(
                "username-login",
                JSONObject()
                    .put("username", u)
                    .put("password", p)
            ) { result ->
                loading(false)

                val access = result.optString("access_token")

                if (access.isNotEmpty()) {
                    authAccessToken = access
                    authRefreshToken = result.optString("refresh_token")
                    authUserId = result.optJSONObject("user")
                        ?.optString("id")
                    currentUsername = u

                    saveAuthSession()
                    createDashboard()
                    toast("Login successful.")
                } else {
                    toast(
                        result.optString(
                            "error",
                            "Login failed. Check your details."
                        )
                    )
                }
            }
        }

        button("CREATE ACCOUNT", green) {
            createSignupForm()
        }

        button("FORGOT PASSWORD", navy) {
            createForgotPasswordScreen()
        }

        button("BACK", red) {
            createAuthScreen()
        }
    }

    private fun createSignupForm() {
        showingAuthScreen = true
        currentPage = "signup"

        page()
        heading("CREATE ACCOUNT")

        val username = input("Username (3-20 characters)")
        val email = input("Email Address")
        val password = input("Password (minimum 8 characters)", true)
        val confirm = input("Confirm Password", true)

        button("CREATE ACCOUNT", green) {
            val u = username.text.toString().trim()
            val e = email.text.toString().trim()
            val p = password.text.toString()
            val c = confirm.text.toString()

            if (!u.matches(Regex("^[A-Za-z0-9_]{3,20}$"))) {
                toast("Username must be 3-20 letters, numbers or underscore.")
                return@button
            }

            if (!android.util.Patterns.EMAIL_ADDRESS.matcher(e).matches()) {
                toast("Enter a valid email address.")
                return@button
            }

            if (p.length < 8) {
                toast("Password must contain at least 8 characters.")
                return@button
            }

            if (p != c) {
                toast("Passwords do not match.")
                return@button
            }

            loading(true)

            callEdgeFunction(
                "username-signup",
                JSONObject()
                    .put("username", u)
                    .put("email", e)
                    .put("password", p)
            ) { result ->
                loading(false)

                if (result.has("error")) {
                    toast(result.optString("error"))
                } else {
                    AlertDialog.Builder(this)
                        .setTitle("PayAlert AI")
                        .setMessage(
                            "Account created. Please verify your email using the verification link sent to your registered email address."
                        )
                        .setPositiveButton("OK") { _, _ ->
                            createLoginForm()
                        }
                        .show()
                }
            }
        }

        button("BACK TO LOGIN", navy) {
            createLoginForm()
        }
    }

    private fun createForgotPasswordScreen() {
        showingAuthScreen = true
        currentPage = "forgot"

        page()
        heading("FORGOT PASSWORD")

        val username = input("Enter your username")

        button("SEND RESET LINK", blue) {
            val u = username.text.toString().trim()

            if (u.isEmpty()) {
                toast("Enter your username.")
                return@button
            }

            loading(true)

            callEdgeFunction(
                "username-forgot-password",
                JSONObject().put("username", u)
            ) { result ->
                loading(false)

                AlertDialog.Builder(this)
                    .setTitle("PayAlert AI")
                    .setMessage(
                        result.optString(
                            "message",
                            "If the account exists, a password reset link will be sent to its registered email."
                        )
                    )
                    .setPositiveButton("OK") { _, _ ->
                        createLoginForm()
                    }
                    .show()
            }
        }

        button("BACK TO LOGIN", navy) {
            createLoginForm()
        }
    }

    private fun createPasswordResetScreen() {
        showingAuthScreen = true
        currentPage = "reset"

        page()
        heading("CREATE NEW PASSWORD")

        val password = input("New Password", true)
        val confirm = input("Confirm New Password", true)

        button("UPDATE PASSWORD", green) {
            val p = password.text.toString()
            val c = confirm.text.toString()

            if (p.length < 8 || p != c) {
                toast("Check your password. Minimum 8 characters required.")
                return@button
            }

            thread {
                try {
                    val result = request(
                        "$supabaseUrl/auth/v1/user",
                        "PUT",
                        JSONObject().put("password", p).toString(),
                        true
                    )

                    runOnUiThread {
                        if (result.has("id")) {
                            clearAuthSession()
                            createLoginForm()
                            toast("Password updated successfully.")
                        } else {
                            toast("Password update failed. Try again.")
                        }
                    }
                } catch (e: Exception) {
                    runOnUiThread {
                        toast("Network error.")
                    }
                }
            }
        }
    }

    // ---------------- DASHBOARD ----------------

    private fun createDashboard() {
        showingAuthScreen = false
        showingSettings = false
        currentPage = "home"

        page()

        heading("PAYALERT AI")
        subtitle("Welcome, $currentUsername")
        addSpace(10)

        card("PAYMENT MONITORING") {
            text("Monitor incoming and outgoing payment notifications.")
            text("Notification access is required for automatic detection.")
        }

        val payments = getPayments()

        val incoming = payments.filter {
            it.optString("type").equals("received", true) ||
                it.optString("type").equals("incoming", true)
        }

        val outgoing = payments.filter {
            it.optString("type").equals("sent", true) ||
                it.optString("type").equals("outgoing", true)
        }

        val totalIncoming = incoming.sumOf {
            it.optDouble("amount", 0.0)
        }

        val totalOutgoing = outgoing.sumOf {
            it.optDouble("amount", 0.0)
        }

        card("TOTAL TRANSACTIONS") {
            text(payments.length().toString(), 27, blue)
        }

        card("TOTAL RECEIVED") {
            text("₹${"%.2f".format(totalIncoming)}", 24, green)
        }

        card("TOTAL SENT") {
            text("₹${"%.2f".format(totalOutgoing)}", 24, red)
        }

        button("PAYMENT HISTORY", blue) {
            createHistoryScreen()
        }

        button("REPORTS & ANALYTICS", green) {
            createReportsScreen()
        }

        button("SUBSCRIPTION PLANS", navy) {
            createSubscriptionScreen()
        }

        button("SETTINGS", navy) {
            createSettingsScreen()
        }

        button("ADMIN PANEL", blue) {
            checkAdminAccess()
        }

        button("REFRESH DASHBOARD", green) {
            createDashboard()
        }

        button("LOGOUT", red) {
            AlertDialog.Builder(this)
                .setTitle("PayAlert AI")
                .setMessage("Are you sure you want to logout?")
                .setNegativeButton("CANCEL", null)
                .setPositiveButton("LOGOUT") { _, _ ->
                    clearAuthSession()
                    createAuthScreen()
                    toast("Logout successful.")
                }
                .show()
        }
    }

    // ---------------- PAYMENT HISTORY ----------------

    private fun getPayments(): JSONArray {
        val raw = prefs.getString("payments", "[]") ?: "[]"

        return try {
            JSONArray(raw)
        } catch (_: Exception) {
            JSONArray()
        }
    }

    private fun savePayments(data: JSONArray) {
        prefs.edit()
            .putString("payments", data.toString())
            .apply()
    }

    private fun createHistoryScreen() {
        currentPage = "history"
        page()

        heading("PAYMENT HISTORY")

        val payments = getPayments()

        if (payments.length() == 0) {
            text("No payment records found.", 16, Color.GRAY)
        }

        for (i in payments.length() - 1 downTo 0) {
            val p = payments.optJSONObject(i) ?: continue

            card("₹${p.optString("amount", "0")}") {
                text("Type: ${p.optString("type")}")
                text("App: ${p.optString("app")}")
                text("Date: ${p.optString("date")}")
                text("Reference: ${p.optString("reference")}")
            }
        }

        button("CLEAR HISTORY", red) {
            AlertDialog.Builder(this)
                .setTitle("Clear Payment History")
                .setMessage("Delete all locally saved payment records?")
                .setNegativeButton("CANCEL", null)
                .setPositiveButton("DELETE") { _, _ ->
                    savePayments(JSONArray())
                    createHistoryScreen()
                }
                .show()
        }

        button("BACK TO DASHBOARD", navy) {
            createDashboard()
        }
    }

    // ---------------- REPORTS ----------------

    private fun createReportsScreen() {
        currentPage = "reports"
        page()

        heading("REPORTS & ANALYTICS")

        val payments = getPayments()

        val today = java.text.SimpleDateFormat(
            "yyyy-MM-dd",
            java.util.Locale.getDefault()
        ).format(java.util.Date())

        var dailyCount = 0
        var weeklyCount = 0
        var monthlyCount = 0
        var dailyAmount = 0.0
        var weeklyAmount = 0.0
        var monthlyAmount = 0.0

        val calendar = java.util.Calendar.getInstance()
        val month = calendar.get(java.util.Calendar.MONTH)
        val year = calendar.get(java.util.Calendar.YEAR)

        val weekCalendar = calendar.clone() as java.util.Calendar
        weekCalendar.add(java.util.Calendar.DAY_OF_YEAR, -6)

        for (i in 0 until payments.length()) {
            val p = payments.optJSONObject(i) ?: continue
            val date = p.optString("date")
            val amount = p.optDouble("amount", 0.0)

            if (date.startsWith(today)) {
                dailyCount++
                dailyAmount += amount
            }

            try {
                val parsed = java.text.SimpleDateFormat(
                    "yyyy-MM-dd",
                    java.util.Locale.getDefault()
                ).parse(date.take(10))

                if (parsed != null) {
                    val transactionCalendar =
                        java.util.Calendar.getInstance()

                    transactionCalendar.time = parsed

                    if (!transactionCalendar.before(weekCalendar)) {
                        weeklyCount++
                        weeklyAmount += amount
                    }

                    if (
                        transactionCalendar.get(java.util.Calendar.MONTH) == month &&
                        transactionCalendar.get(java.util.Calendar.YEAR) == year
                    ) {
                        monthlyCount++
                        monthlyAmount += amount
                    }
                }
            } catch (_: Exception) {
            }
        }

        card("DAILY REPORT") {
            text("Transactions: $dailyCount")
            text("Amount: ₹${"%.2f".format(dailyAmount)}")
        }

        card("LAST 7 DAYS REPORT") {
            text("Transactions: $weeklyCount")
            text("Amount: ₹${"%.2f".format(weeklyAmount)}")
        }

        card("MONTHLY REPORT") {
            text("Transactions: $monthlyCount")
            text("Amount: ₹${"%.2f".format(monthlyAmount)}")
        }

        button("BACK", navy) {
            createDashboard()
        }
    }

    // ---------------- SETTINGS ----------------

    private fun createSettingsScreen() {
        currentPage = "settings"
        showingSettings = true

        page()
        heading("SETTINGS")

        button("ENABLE NOTIFICATION ACCESS", blue) {
            try {
                startActivity(
                    Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")
                )
            } catch (_: Exception) {
                toast("Please open Android Notification Access settings.")
            }
        }

        val incomingSwitch = Switch(this)
        incomingSwitch.text = "Incoming Payment Sound"
        incomingSwitch.setTextColor(navy)
        incomingSwitch.isChecked =
            prefs.getBoolean("incoming_sound_enabled", true)

        incomingSwitch.setOnCheckedChangeListener { _, checked ->
            prefs.edit()
                .putBoolean("incoming_sound_enabled", checked)
                .apply()
        }

        content.addView(incomingSwitch)

        val outgoingSwitch = Switch(this)
        outgoingSwitch.text = "Outgoing Payment Sound"
        outgoingSwitch.setTextColor(navy)
        outgoingSwitch.isChecked =
            prefs.getBoolean("outgoing_sound_enabled", true)

        outgoingSwitch.setOnCheckedChangeListener { _, checked ->
            prefs.edit()
                .putBoolean("outgoing_sound_enabled", checked)
                .apply()
        }

        content.addView(outgoingSwitch)

        subtitle("SELECT APP LANGUAGE")

        val selectedLanguage = prefs.getString("app_language", "English")
        val spinner = Spinner(this)

        spinner.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            languages
        )

        val selectedIndex = languages.indexOf(selectedLanguage)
        spinner.setSelection(if (selectedIndex >= 0) selectedIndex else 0)

        spinner.onItemSelectedListener =
            object : android.widget.AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}

                override fun onItemSelected(
                    parent: android.widget.AdapterView<*>?,
                    view: View?,
                    position: Int,
                    id: Long
                ) {
                    prefs.edit()
                        .putString("app_language", languages[position])
                        .putString("app_language_code", languageCodes[position])
                        .apply()
                }
            }

        content.addView(spinner)

        button("BACK TO DASHBOARD", navy) {
            createDashboard()
        }
    }

    // ---------------- SUBSCRIPTION ----------------

    private fun createSubscriptionScreen() {
        currentPage = "subscription"
        page()

        heading("SUBSCRIPTION PLANS")
        text("Choose a monthly or yearly plan.", 15, Color.GRAY)

        loading(true)

        thread {
            try {
                val connection = URL(
                    "$supabaseUrl/rest/v1/subscription_plans?select=*&is_active=eq.true&order=sort_order.asc"
                ).openConnection() as HttpURLConnection

                connection.requestMethod = "GET"
                connection.setRequestProperty("apikey", supabaseAnonKey)
                connection.setRequestProperty(
                    "Authorization",
                    "Bearer $supabaseAnonKey"
                )

                val response = connection.inputStream
                    .bufferedReader().use { it.readText() }

                val plans = JSONArray(response)

                runOnUiThread {
                    loading(false)

                    for (i in 0 until plans.length()) {
                        val plan = plans.getJSONObject(i)
                        showPlan(plan)
                    }
                }

            } catch (e: Exception) {
                runOnUiThread {
                    loading(false)
                    text("Unable to load plans. Please try again.", 15, red)
                }
            }
        }

        button("BACK", navy) {
            createDashboard()
        }
    }

    private fun showPlan(plan: JSONObject) {
        val name = plan.optString("plan_name")
        val id = plan.optString("id")
        val monthly = plan.optDouble("monthly_price")
        val yearly = plan.optDouble("yearly_price")

        card(name) {
            text("Monthly: ₹$monthly")
            text("Yearly: ₹$yearly")

            button("SELECT MONTHLY", blue) {
                selectPlan(id, "monthly", monthly, name)
            }

            button("SELECT YEARLY", green) {
                selectPlan(id, "yearly", yearly, name)
            }
        }
    }

    private fun selectPlan(
        planId: String,
        period: String,
        amount: Double,
        name: String
    ) {
        AlertDialog.Builder(this)
            .setTitle("Confirm Subscription")
            .setMessage(
                "$name\nBilling: $period\nAmount: ₹$amount\n\nContinue to payment?"
            )
            .setNegativeButton("CANCEL", null)
            .setPositiveButton("CONTINUE") { _, _ ->
                loadPaymentSettings(planId, period, amount, name)
            }
            .show()
    }

    private fun loadPaymentSettings(
        planId: String,
        period: String,
        amount: Double,
        name: String
    ) {
        thread {
            try {
                val connection = URL(
                    "$supabaseUrl/rest/v1/payalert_payment_settings?select=*&id=eq.1"
                ).openConnection() as HttpURLConnection

                connection.setRequestProperty("apikey", supabaseAnonKey)
                connection.setRequestProperty(
                    "Authorization",
                    "Bearer $supabaseAnonKey"
                )

                val response = connection.inputStream
                    .bufferedReader().use { it.readText() }

                val settings = JSONArray(response)
                val setting = settings.optJSONObject(0)

                runOnUiThread {
                    if (setting == null) {
                        toast("Payment QR is not configured.")
                        return@runOnUiThread
                    }

                    showPaymentForm(
                        planId,
                        period,
                        amount,
                        name,
                        setting.optString("upi_id"),
                        setting.optString("payee_name"),
                        setting.optString("qr_image_url")
                    )
                }
            } catch (e: Exception) {
                runOnUiThread {
                    toast("Unable to load payment details.")
                }
            }
        }
    }

    private fun showPaymentForm(
        planId: String,
        period: String,
        amount: Double,
        name: String,
        upiId: String,
        payee: String,
        qrUrl: String
    ) {
        page()
        heading("UPI PAYMENT")

        text("Plan: $name")
        text("Billing: $period")
        text("Amount: ₹$amount")
        text("Payee: $payee")
        text("UPI ID: $upiId")

        if (qrUrl.isNotEmpty()) {
            button("OPEN PAYMENT QR", blue) {
                try {
                    startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse(qrUrl))
                    )
                } catch (_: Exception) {
                    toast("Unable to open QR image.")
                }
            }
        }

        val utr = input("Enter UTR / Transaction Reference")

        button("SUBMIT PAYMENT", green) {
            val reference = utr.text.toString().trim()

            if (reference.length < 6) {
                toast("Enter a valid UTR number.")
                return@button
            }

            submitPaymentRequest(planId, period, reference)
        }

        button("BACK", navy) {
            createSubscriptionScreen()
        }
    }

    private fun submitPaymentRequest(
        planId: String,
        period: String,
        utr: String
    ) {
        thread {
            try {
                val result = request(
                    "$supabaseUrl/rest/v1/rpc/submit_payalert_payment_request",
                    "POST",
                    JSONObject()
                        .put("p_plan_id", planId)
                        .put("p_billing_period", period)
                        .put("p_utr", utr)
                        .toString(),
                    true
                )

                runOnUiThread {
                    toast(
                        "Payment request submitted. Wait for Admin verification."
                    )
                    createDashboard()
                }
            } catch (e: Exception) {
                runOnUiThread {
                    toast("Payment submission failed. Please try again.")
                }
            }
        }
    }

    // ---------------- ADMIN ----------------

    private fun checkAdminAccess() {
        thread {
            try {
                val result = request(
                    "$supabaseUrl/rest/v1/admin_users?select=is_admin&user_id=eq.$authUserId",
                    "GET",
                    null,
                    true
                )

                runOnUiThread {
                    createAdminPanel()
                }
            } catch (e: Exception) {
                runOnUiThread {
                    toast("Unable to verify Admin access.")
                }
            }
        }
    }

    private fun createAdminPanel() {
        currentPage = "admin"
        page()

        heading("ADMIN PANEL")

        button("PENDING PAYMENT REQUESTS", blue) {
            loadAdminPayments()
        }

        button("BACK TO DASHBOARD", navy) {
            createDashboard()
        }
    }

    private fun loadAdminPayments() {
        thread {
            try {
                val result = request(
                    "$supabaseUrl/rest/v1/rpc/get_payalert_pending_payments",
                    "POST",
                    "{}",
                    true
                )

                runOnUiThread {
                    toast("Admin payment request loaded.")
                    createAdminPanel()
                }
            } catch (e: Exception) {
                runOnUiThread {
                    toast("Unable to load pending payments.")
                }
            }
        }
    }

    // ---------------- UI HELPERS ----------------

    private fun page() {
        root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(light)

        val scroll = ScrollView(this)

        content = LinearLayout(this)
        content.orientation = LinearLayout.VERTICAL
        content.setPadding(dp(18), dp(20), dp(18), dp(30))

        scroll.addView(content)

        root.addView(
            scroll,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT
            )
        )

        setContentView(root)
    }

    private fun heading(value: String) {
        val v = TextView(this)
        v.text = value
        v.textSize = 25f
        v.setTextColor(navy)
        v.typeface = Typeface.DEFAULT_BOLD
        v.gravity = Gravity.CENTER
        v.setPadding(0, dp(15), 0, dp(12))
        content.addView(v)
    }

    private fun subtitle(value: String) {
        val v = TextView(this)
        v.text = value
        v.textSize = 15f
        v.setTextColor(Color.DKGRAY)
        v.gravity = Gravity.CENTER
        v.setPadding(0, dp(5), 0, dp(12))
        content.addView(v)
    }

    private fun text(
        value: String,
        size: Int = 15,
        color: Int = navy
    ) {
        val v = TextView(this)
        v.text = value
        v.textSize = size.toFloat()
        v.setTextColor(color)
        v.setPadding(dp(5), dp(5), dp(5), dp(5))
        content.addView(v)
    }

    private fun input(
        hint: String,
        password: Boolean = false
    ): EditText {
        val edit = EditText(this)
        edit.hint = hint
        edit.textSize = 16f
        edit.setSingleLine(true)
        edit.setPadding(dp(12), dp(8), dp(12), dp(8))

        if (password) {
            edit.inputType =
                android.text.InputType.TYPE_CLASS_TEXT or
                    android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
        }

        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )

        params.setMargins(0, dp(7), 0, dp(7))
        content.addView(edit, params)

        return edit
    }

    private fun button(
        value: String,
        color: Int,
        action: () -> Unit
    ) {
        val b = Button(this)
        b.text = value
        b.setTextColor(white)
        b.setBackgroundColor(color)
        b.textSize = 14f
        b.setOnClickListener { action() }

        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )

        params.setMargins(0, dp(6), 0, dp(6))
        content.addView(b, params)
    }

    private fun card(
        title: String,
        block: LinearLayout.() -> Unit
    ) {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(dp(14), dp(12), dp(14), dp(12))
        box.setBackgroundColor(white)

        val heading = TextView(this)
        heading.text = title
        heading.textSize = 18f
        heading.setTextColor(navy)
        heading.typeface = Typeface.DEFAULT_BOLD

        box.addView(heading)
        box.block()

        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )

        params.setMargins(0, dp(7), 0, dp(7))
        content.addView(box, params)
    }

    private fun addSpace(value: Int) {
        val space = View(this)
        content.addView(
            space,
            LinearLayout.LayoutParams(
                1,
                dp(value)
            )
        )
    }

    private fun loading(show: Boolean) {
        if (!::content.isInitialized) return

        if (show) {
            text("Please wait...", 14, blue)
        }
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)

        intent.data?.let {
            handleAuthCallback(it)
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        when {
            showingAuthScreen -> {
                when (currentPage) {
                    "signup", "forgot" -> createLoginForm()
                    "reset" -> createLoginForm()
                    "login" -> createAuthScreen()
                    else -> createAuthScreen()
                }
            }

            showingSettings -> createDashboard()

            else -> createDashboard()
        }
    }
}
