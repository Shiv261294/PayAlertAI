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
import java.util.Calendar
import java.util.Date
import java.util.Locale
import android.net.Uri
import java.net.HttpURLConnection
import java.net.URL
import java.io.OutputStreamWriter
import java.io.BufferedReader
import java.io.InputStreamReader
import org.json.JSONObject
import kotlin.concurrent.thread
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import java.io.File
import java.io.FileOutputStream
import android.os.Environment
import android.content.pm.PackageManager
import androidx.core.content.FileProvider
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

class MainActivity : Activity() {
    // DASHBOARD UPDATE BUTTON
private var dashboardUpdateButton: TextView? = null

// PayAlert AI Authentication

private val supabaseUrl =
"https://twdmuluvntdxuvhkopyp.supabase.co"

private val supabaseAnonKey =
"sb_publishable_54vGk5z4bpBA6KHt26NERA_X7cX8Cvd"

private var authAccessToken: String? = null
private var authDeviceSessionId: String? = null 
private var isValidatingDeviceSession = false    
private var authRefreshToken: String? = null
private var authUserId: String? = null
private var currentUsername: String? = null

// =====================================

// SECURE AUTH SESSION STORAGE
// =====================================

private val authKeyAlias = "PayAlertAI_Auth_Key"

private fun getAuthSecretKey(): SecretKey {
val keyStore = KeyStore.getInstance("AndroidKeyStore")
keyStore.load(null)

val existingKey = keyStore.getKey(authKeyAlias, null)  

if (existingKey != null) {  
    return existingKey as SecretKey  
}  

val keyGenerator = KeyGenerator.getInstance(  
    KeyProperties.KEY_ALGORITHM_AES,  
    "AndroidKeyStore"  
)  

val keySpec = KeyGenParameterSpec.Builder(  
    authKeyAlias,  
    KeyProperties.PURPOSE_ENCRYPT or  
        KeyProperties.PURPOSE_DECRYPT  
)  
    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)  
    .setEncryptionPaddings(  
        KeyProperties.ENCRYPTION_PADDING_NONE  
    )  
    .setKeySize(256)  
    .setRandomizedEncryptionRequired(true)  
    .build()  

keyGenerator.init(keySpec)  

return keyGenerator.generateKey()

}

private fun saveAuthSession() {
try {
val session = JSONObject().apply {
put("access_token", authAccessToken)
put("refresh_token", authRefreshToken)
put("user_id", authUserId)
put("username", currentUsername)
put("device_session_id", authDeviceSessionId ?: "")
}

val cipher = Cipher.getInstance("AES/GCM/NoPadding")  

    cipher.init(  
        Cipher.ENCRYPT_MODE,  
        getAuthSecretKey()  
    )  

    val encrypted = cipher.doFinal(  
        session.toString().toByteArray(Charsets.UTF_8)  
    )  

    val prefs = getSharedPreferences(  
        "PayAlertAI",  
        MODE_PRIVATE  
    )  

    prefs.edit()  
        .putString(  
            "auth_session_data",  
            Base64.encodeToString(encrypted, Base64.NO_WRAP)  
        )  
        .putString(  
            "auth_session_iv",  
            Base64.encodeToString(  
                cipher.iv,  
                Base64.NO_WRAP  
            )  
        )  
        .apply()  

} catch (e: Exception) {  
    e.printStackTrace()  
}

}

private fun loadAuthSession(): Boolean {
return try {
val prefs = getSharedPreferences(
"PayAlertAI",
MODE_PRIVATE
)

val encryptedText = prefs.getString(  
        "auth_session_data",  
        null  
    ) ?: return false  

    val ivText = prefs.getString(  
        "auth_session_iv",  
        null  
    ) ?: return false  

    val cipher = Cipher.getInstance("AES/GCM/NoPadding")  

    cipher.init(  
        Cipher.DECRYPT_MODE,  
        getAuthSecretKey(),  
        GCMParameterSpec(  
            128,  
            Base64.decode(ivText, Base64.NO_WRAP)  
        )  
    )  

    val decrypted = cipher.doFinal(  
        Base64.decode(encryptedText, Base64.NO_WRAP)  
    )  

    val session = JSONObject(  
        String(decrypted, Charsets.UTF_8)  
    )  

    authAccessToken = session.optString("access_token")  
    authRefreshToken = session.optString("refresh_token")  
    authUserId = session.optString("user_id")  
    currentUsername = session.optString("username")  
authDeviceSessionId =
    session.optString("device_session_id", "").takeIf { it.isNotBlank() }
    !authAccessToken.isNullOrBlank() &&  
        !authRefreshToken.isNullOrBlank()  

} catch (e: Exception) {  
    false  
}

}

private fun clearAuthSession() {
getSharedPreferences(
"PayAlertAI",
MODE_PRIVATE
).edit()
.remove("auth_session_data")
.remove("auth_session_iv")
.apply()

authAccessToken = null  
authRefreshToken = null  
authUserId = null  
currentUsername = null
authDeviceSessionId = null    

}

// =====================================
// AUTOMATIC AUTH TOKEN REFRESH
// =====================================

private fun refreshAuthSession(
callback: (Boolean, String) -> Unit
) {
val refreshToken = authRefreshToken

if (refreshToken.isNullOrBlank()) {  
    callback(false, "Please login again.")  
    return  
}  

thread {  
    var connection: HttpURLConnection? = null  

    try {  
        val url = URL(  
            "$supabaseUrl/auth/v1/token?grant_type=refresh_token"  
        )  

        connection = url.openConnection() as HttpURLConnection  

        connection.requestMethod = "POST"  
        connection.connectTimeout = 15000  
        connection.readTimeout = 15000  
        connection.doOutput = true  

        connection.setRequestProperty(  
            "Content-Type",  
            "application/json"  
        )  

        connection.setRequestProperty(  
            "apikey",  
            supabaseAnonKey  
        )  

        val request = JSONObject().apply {  
            put("refresh_token", refreshToken)  
        }  

        OutputStreamWriter(connection.outputStream).use {  
            it.write(request.toString())  
            it.flush()  
        }  

        val responseCode = connection.responseCode  

        val stream =  
            if (responseCode in 200..299) {  
                connection.inputStream  
            } else {  
                connection.errorStream  
            }  

        val responseText = stream?.bufferedReader()?.use {  
            it.readText()  
        } ?: ""  

        val response = JSONObject(  
            if (responseText.isBlank()) "{}"  
            else responseText  
        )  

        if (responseCode in 200..299) {  

            val newAccessToken =  
                response.optString("access_token")  

            val newRefreshToken =  
                response.optString("refresh_token")  

            if (  
                newAccessToken.isBlank() ||  
                newRefreshToken.isBlank()  
            ) {  
                runOnUiThread {  
                    callback(false, "Invalid session response.")  
                }  
                return@thread  
            }  

            authAccessToken = newAccessToken  
            authRefreshToken = newRefreshToken  

            val user = response.optJSONObject("user")  

            if (user != null) {  
                authUserId = user.optString("id", authUserId)  
            }  

            saveAuthSession()  

            runOnUiThread {  
                callback(true, "Session refreshed successfully.")  
            }  

        } else {  
            clearAuthSession()  

            runOnUiThread {  
                callback(false, "Session expired. Please login again.")  
            }  
        }  

    } catch (e: Exception) {  
        runOnUiThread {  
            callback(false, "Network error. Please try again.")  
        }  

    } finally {  
        connection?.disconnect()  
    }  
}

}

// =====================================

// PAYALERT AI AUTHENTICATION API
// =====================================

private fun callAuthFunction(
functionName: String,
requestData: JSONObject,
callback: (JSONObject?, String?) -> Unit
) {
thread {
var connection: HttpURLConnection? = null

try {  
        val url = URL(  
            "$supabaseUrl/functions/v1/$functionName"  
        )  

        connection = url.openConnection() as HttpURLConnection  

        connection.requestMethod = "POST"  
        connection.connectTimeout = 15000  
        connection.readTimeout = 15000  
        connection.doOutput = true  

        connection.setRequestProperty(  
            "Content-Type",  
            "application/json"  
        )  

        connection.setRequestProperty(  
            "apikey",  
            supabaseAnonKey  
        )  

        connection.setRequestProperty(  
            "Authorization",  
            "Bearer $supabaseAnonKey"  
        )  

        OutputStreamWriter(connection.outputStream).use {  
            it.write(requestData.toString())  
            it.flush()  
        }  

        val responseCode = connection.responseCode  

        val responseStream =  
            if (responseCode in 200..299) {  
                connection.inputStream  
            } else {  
                connection.errorStream  
            }  

        val responseText =  
            responseStream?.bufferedReader()?.use {  
                it.readText()  
            } ?: ""  

        val responseJson = JSONObject(  
            if (responseText.isBlank()) "{}"  
            else responseText  
        )  

        if (responseCode in 200..299) {  
            runOnUiThread {  
                callback(responseJson, null)  
            }  
        } else {  
            val errorMessage = responseJson.optString(  
                "error",  
                "Request failed. Please try again."  
            )  

            runOnUiThread {  
                callback(null, errorMessage)  
            }  
        }  

    } catch (e: Exception) {  
        runOnUiThread {  
            callback(  
                null,  
                "Network error. Please check your internet connection."  
            )  
        }  
    } finally {  
        connection?.disconnect()  
    }  
}

}

// =====================================
// USERNAME LOGIN
// =====================================

private fun loginWithUsername(
username: String,
password: String,
callback: (Boolean, String) -> Unit
) {
val request = JSONObject().apply {
put("username", username.trim())
put("password", password)
}

callAuthFunction(  
    "username-login",  
    request  
) { response, error ->  

    if (response == null) {  
        callback(  
            false,  
            error ?: "Login failed"  
        )  
        return@callAuthFunction  
    }  

    val session = response.optJSONObject("session")  

    if (!response.optBoolean("success") || session == null) {  
        callback(  
            false,  
            "Invalid login response. Please try again."  
        )  
        return@callAuthFunction  
    }  

    authAccessToken = session.optString("access_token")  
    authRefreshToken = session.optString("refresh_token")  
    authUserId = response.optString("user_id")  
    currentUsername = response.optString("username", username)
authDeviceSessionId =
    response.optString("device_session_id", "").takeIf { it.isNotBlank() }
    
saveAuthSession()
callback(
true,
"Login successful"
)
}
}

// =====================================
// USERNAME SIGNUP
// =====================================

private fun signupWithUsername(
username: String,
email: String,
password: String,
callback: (Boolean, String) -> Unit
) {
val request = JSONObject().apply {
put("username", username.trim())
put("email", email.trim())
put("password", password)
}

callAuthFunction(  
    "username-signup",  
    request  
) { response, error ->  

    if (response == null) {  
        callback(  
            false,  
            error ?: "Signup failed"  
        )  
        return@callAuthFunction  
    }  

    val session = response.optJSONObject("session")  

    if (session != null) {  
        authAccessToken = session.optString("access_token")  
        authRefreshToken = session.optString("refresh_token")  
        authUserId = response.optString("user_id")  
        currentUsername = username.trim()  
        saveAuthSession()  
    }  

    callback(  
        true,  
        response.optString(  
            "message",  
            "Please verify your email."  
        )  
    )  
}

}

// =====================================
// FORGOT PASSWORD
// =====================================

private fun forgotPassword(
username: String,
callback: (Boolean, String) -> Unit
) {
val request = JSONObject().apply {
put("username", username.trim())
}

callAuthFunction(  
    "username-forgot-password",  
    request  
) { response, error ->  

    if (response == null) {  
        callback(  
            false,  
            error ?: "Unable to process request"  
        )  
        return@callAuthFunction  
    }  

    callback(  
        response.optBoolean("success"),  
        response.optString(  
            "message",  
            "Please try again."  
        )  
    )  
}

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

private val languageCodes = arrayOf(  
    "en", "hi", "mr", "gu", "bn", "ta",  
    "te", "kn", "ml", "pa", "ur", "or"  
)  

private val languageNames = arrayOf(  
    "English", "हिंदी", "मराठी", "ગુજરાતી",  
    "বাংলা", "தமிழ்", "తెలుగు", "ಕನ್ನಡ",  
    "മലയാളം", "ਪੰਜਾਬੀ", "اردو", "ଓଡ଼ିଆ"  
)  

private val translations = mapOf(  
    "dashboard" to arrayOf(  
        "Dashboard", "डैशबोर्ड", "डॅशबोर्ड", "ડેશબોર્ડ",  
        "ড্যাশবোর্ড", "டாஷ்போர்டு", "డాష్‌బోర్డ్", "ಡ್ಯಾಶ್‌ಬೋರ್ಡ್",  
        "ഡാഷ്ബോർഡ്", "ਡੈਸ਼ਬੋਰਡ", "ڈیش بورڈ", "ଡ୍ୟାସବୋର୍ଡ"  
    ),  
    "settings" to arrayOf(  
        "Settings", "सेटिंग्स", "सेटिंग्ज", "સેટિંગ્સ",  
        "সেটিংস", "அமைப்புகள்", "సెట్టింగ్స్", "ಸೆಟ್ಟಿಂಗ್‌ಗಳು",  
        "ക്രമീകരണങ്ങൾ", "ਸੈਟਿੰਗਾਂ", "ترتیبات", "ସେଟିଂସ୍"  
    ),  
    "reports" to arrayOf(  
        "Reports & Analytics", "रिपोर्ट और विश्लेषण",  
        "अहवाल आणि विश्लेषण", "રિપોર્ટ અને વિશ્લેષણ",  
        "রিপোর্ট ও বিশ্লেষণ", "அறிக்கைகள்",  
        "నివేదికలు", "ವರದಿಗಳು", "റിപ്പോർട്ടുകൾ",  
        "ਰਿਪੋਰਟਾਂ", "رپورٹس", "ରିପୋର୍ଟ"  
    ),  
    "total_payments" to arrayOf(  
        "Total Payment Volume", "कुल भुगतान राशि",  
        "एकूण पेमेंट रक्कम", "કુલ ચુકવણી",  
        "মোট পেমেন্ট", "மொத்த பணம்",  
        "మొత్తం చెల్లింపులు", "ಒಟ್ಟು ಪಾವತಿ",  
        "മൊത്തം പേയ്മെന്റ്", "ਕੁੱਲ ਭੁਗਤਾਨ",  
        "کل ادائیگی", "ମୋଟ ପେମେଣ୍ଟ"  
    ),  
    "money_received" to arrayOf(  
        "Money Received", "प्राप्त राशि", "मिळालेली रक्कम",  
        "મળેલી રકમ", "প্রাপ্ত অর্থ", "பெறப்பட்ட தொகை",  
        "అందిన మొత్తం", "ಸ್ವೀಕರಿಸಿದ ಹಣ",  
        "ലഭിച്ച പണം", "ਪ੍ਰਾਪਤ ਰਕਮ",  
        "موصول رقم", "ପ୍ରାପ୍ତ ରାଶି"  
    ),  
    "money_sent" to arrayOf(  
        "Money Sent", "भेजी गई राशि", "पाठवलेली रक्कम",  
        "મોકલેલી રકમ", "পাঠানো অর্থ", "அனுப்பிய தொகை",  
        "పంపిన మొత్తం", "ಕಳುಹಿಸಿದ ಹಣ",  
        "അയച്ച പണം", "ਭੇਜੀ ਰਕਮ",  
        "بھیجی گئی رقم", "ପଠାଯାଇଥିବା ରାଶି"  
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
        "Refresh", "रिफ्रेश", "रिफ्रेश", "રિફ્રેશ",  
        "রিফ্রেশ", "புதுப்பிக்க", "రిఫ్రెష్",  
        "ರಿಫ್ರೆಶ್", "പുതുക്കുക", "ਰਿਫ੍ਰੈਸ਼",  
        "ریفریش", "ରିଫ୍ରେସ୍"  
    ),  
    "incoming_sound" to arrayOf(  
        "Incoming Payment Sound", "पैसे आने की आवाज",  
        "पैसे मिळण्याचा आवाज", "પૈસા મળવાનો અવાજ",  
        "টাকা পাওয়ার শব্দ", "பணம் வந்த ஒலி",  
        "డబ్బు వచ్చిన శబ్దం", "ಹಣ ಬಂದ ಶಬ್ದ",  
        "പണം ലഭിച്ച ശബ്ദം", "ਪੈਸੇ ਆਉਣ ਦੀ ਆਵਾਜ਼",  
        "رقم موصول ہونے کی آواز", "ଟଙ୍କା ଆସିବା ଶବ୍ଦ"  
    ),  
    "outgoing_sound" to arrayOf(  
        "Outgoing Payment Sound", "पैसे भेजने की आवाज",  
        "पैसे पाठवण्याचा आवाज", "પૈસા મોકલવાનો અવાજ",  
        "টাকা পাঠানোর শব্দ", "பணம் அனுப்பிய ஒலி",  
        "డబ్బు పంపిన శబ్దం", "ಹಣ ಕಳುಹಿಸಿದ ಶಬ್ದ",  
        "പണം അയച്ച ശബ്ദം", "ਪੈਸੇ ਭੇਜਣ ਦੀ ਆਵਾਜ਼",  
        "رقم بھیجنے کی آواز", "ଟଙ୍କା ପଠାଇବା ଶବ୍ଦ"  
    ),  
    "payment_monitoring" to arrayOf(  
        "PAYMENT MONITORING ACTIVE",  
        "भुगतान निगरानी सक्रिय",  
        "पेमेंट मॉनिटरिंग सुरू",  
        "ચુકવણી મોનિટરિંગ સક્રિય",  
        "পেমেন্ট পর্যবেক্ষণ সক্রিয়",  
        "பணம் கண்காணிப்பு செயலில்",  
        "చెల్లింపు పర్యవేక్షణ ప్రారంభం",  
        "ಪಾವತಿ ಮೇಲ್ವಿಚಾರಣೆ ಸಕ್ರಿಯ",  
        "പേയ്മെന്റ് നിരീക്ഷണം സജീവം",  
        "ਭੁਗਤਾਨ ਨਿਗਰਾਨੀ ਸਰਗਰਮ",  
        "ادائیگی کی نگرانی فعال",  
        "ପେମେଣ୍ଟ ନିରୀକ୍ଷଣ ସକ୍ରିୟ"  
    ),  
    "monitoring_status" to arrayOf(  
"Monitoring Status", "निगरानी स्थिति", "मॉनिटरिंग स्थिती",  
"મોનિટરિંગ સ્થિતિ", "পর্যবেক্ষণ অবস্থা", "கண்காணிப்பு நிலை",  
"పర్యవేక్షణ స్థితి", "ಮೇಲ್ವಿಚಾರಣೆ ಸ್ಥಿತಿ",  
"നിരീക്ഷണ നില", "ਨਿਗਰਾਨੀ ਸਥਿਤੀ", "نگرانی کی حالت",  
"ନିରୀକ୍ଷଣ ସ୍ଥିତି"

),
"access_required" to arrayOf(
"NOTIFICATION ACCESS REQUIRED", "नोटिफिकेशन एक्सेस जरूरी है",
"नोटिफिकेशन परवानगी आवश्यक आहे", "નોટિફિકેશન ઍક્સેસ જરૂરી છે",
"বিজ্ঞপ্তি অ্যাক্সেস প্রয়োজন", "அறிவிப்பு அனுமதி தேவை",
"నోటిఫికేషన్ అనుమతి అవసరం", "ಅಧಿಸೂಚನೆ ಅನುಮತಿ ಅಗತ್ಯವಿದೆ",
"അറിയിപ്പ് അനുമതി ആവശ്യമാണ്", "ਨੋਟੀਫਿਕੇਸ਼ਨ ਇਜਾਜ਼ਤ ਲੋੜੀਂਦੀ ਹੈ",
"نوٹیفکیشن کی اجازت درکار ہے", "ବିଜ୍ଞପ୍ତି ଅନୁମତି ଆବଶ୍ୟକ"
),
"open_access" to arrayOf(
"OPEN NOTIFICATION ACCESS", "नोटिफिकेशन एक्सेस खोलें",
"नोटिफिकेशन परवानगी उघडा", "નોટિફિકેશન ઍક્સેસ ખોલો",
"বিজ্ঞপ্তি অ্যাক্সেস খুলুন", "அறிவிப்பு அனுமதியைத் திறக்கவும்",
"నోటిఫికేషన్ అనుమతిని తెరవండి", "ಅಧಿಸೂಚನೆ ಅನುಮತಿ ತೆರೆಯಿರಿ",
"അറിയിപ്പ് അനുമതി തുറക്കുക", "ਨੋਟੀਫਿਕੇਸ਼ਨ ਇਜਾਜ਼ਤ ਖੋਲ੍ਹੋ",
"نوٹیفکیشن کی اجازت کھولیں", "ବିଜ୍ଞପ୍ତି ଅନୁମତି ଖୋଲନ୍ତୁ"
),
"today_received" to arrayOf(
"Today's Received", "आज प्राप्त", "आज मिळालेले",
"આજે મળેલ", "আজ প্রাপ্ত", "இன்று பெறப்பட்டது",
"ఈరోజు అందినవి", "ಇಂದು ಸ್ವೀಕರಿಸಿದ",
"ഇന്ന് ലഭിച്ചത്", "ਅੱਜ ਪ੍ਰਾਪਤ", "آج موصول", "ଆଜି ପ୍ରାପ୍ତ"
),
"today_sent" to arrayOf(
"Today's Sent", "आज भेजे", "आज पाठवलेले",
"આજે મોકલેલ", "আজ পাঠানো", "இன்று அனுப்பியது",
"ఈరోజు పంపినవి", "ಇಂದು ಕಳುಹಿಸಿದ",
"ഇന്ന് അയച്ചത്", "ਅੱਜ ਭੇਜੇ", "آج بھیجی", "ଆଜି ପଠାଯାଇଛି"
),
"total_transactions" to arrayOf(
"Total Transactions", "कुल लेनदेन", "एकूण व्यवहार",
"કુલ વ્યવહારો", "মোট লেনদেন", "மொத்த பரிவர்த்தனைகள்",
"మొత్తం లావాదేవీలు", "ಒಟ್ಟು ವಹಿವಾಟುಗಳು",
"മൊത്തം ഇടപാടുകൾ", "ਕੁੱਲ ਲੈਣ-ਦੇਣ", "کل لین دین", "ମୋଟ କାରବାର"
),
"clear_history" to arrayOf(
"CLEAR PAYMENT HISTORY", "भुगतान इतिहास मिटाएँ",
"पेमेंट इतिहास साफ करा", "ચુકવણી ઇતિહાસ સાફ કરો",
"পেমেন্ট ইতিহাস মুছুন", "பரிவர்த்தனை வரலாற்றை அழிக்கவும்",
"చెల్లింపు చరిత్రను తొలగించండి", "ಪಾವತಿ ಇತಿಹಾಸ ಅಳಿಸಿ",
"പേയ്മെന്റ് ചരിത്രം മായ്ക്കുക", "ਭੁਗਤਾਨ ਇਤਿਹਾਸ ਸਾਫ਼ ਕਰੋ",
"ادائیگی کی ہسٹری صاف کریں", "ପେମେଣ୍ଟ ଇତିହାସ ସଫା କରନ୍ତୁ"
),
"no_transactions" to arrayOf(
"No Transactions Yet", "अभी कोई लेनदेन नहीं",
"अद्याप व्यवहार नाहीत", "હજુ કોઈ વ્યવહાર નથી",
"এখনও কোনো লেনদেন নেই", "இன்னும் பரிவர்த்தனைகள் இல்லை",
"ఇంకా లావాదేవీలు లేవు", "ಇನ್ನೂ ವಹಿವಾಟುಗಳಿಲ್ಲ",
"ഇതുവരെ ഇടപാടുകളില്ല", "ਹਾਲੇ ਕੋਈ ਲੈਣ-ਦੇਣ ਨਹੀਂ",
"ابھی کوئی لین دین نہیں", "ଏପର୍ଯ୍ୟନ୍ତ କୌଣସି କାରବାର ନାହିଁ"
),
"daily_report" to arrayOf(
"Daily Report", "दैनिक रिपोर्ट", "दैनिक अहवाल",
"દૈનિક રિપોર્ટ", "দৈনিক রিপোর্ট", "தினசரி அறிக்கை",
"రోజువారీ నివేదిక", "ದೈನಂದಿನ ವರದಿ",
"ദൈനംദിന റിപ്പോർട്ട്", "ਰੋਜ਼ਾਨਾ ਰਿਪੋਰਟ", "روزانہ رپورٹ", "ଦୈନିକ ରିପୋର୍ଟ"
),
"weekly_report" to arrayOf(
"Weekly Report", "साप्ताहिक रिपोर्ट", "साप्ताहिक अहवाल",
"સાપ્તાહિક રિપોર્ટ", "সাপ্তাহিক রিপোর্ট", "வாராந்திர அறிக்கை",
"వారపు నివేదిక", "ವಾರದ ವರದಿ", "പ്രതിവാര റിപ്പോർട്ട്",
"ਹਫ਼ਤਾਵਾਰੀ ਰਿਪੋਰਟ", "ہفتہ وار رپورٹ", "ସାପ୍ତାହିକ ରିପୋର୍ଟ"
),
"monthly_report" to arrayOf(
"Monthly Report", "मासिक रिपोर्ट", "मासिक अहवाल",
"માસિક રિપોર્ટ", "মাসিক রিপোর্ট", "மாதாந்திர அறிக்கை",
"నెలవారీ నివేదిక", "ಮಾಸಿಕ ವರದಿ", "പ്രതിമാസ റിപ്പോർട്ട്",
"ਮਹੀਨਾਵਾਰ ਰਿਪੋਰਟ", "ماہانہ رپورٹ", "ମାସିକ ରିପୋର୍ଟ"
),
"language" to arrayOf(
"Language", "भाषा", "भाषा", "ભાષા", "ভাষা", "மொழி",
"భాష", "ಭಾಷೆ", "ഭാഷ", "ਭਾਸ਼ਾ", "زبان", "ଭାଷା"
),
"apply_language" to arrayOf(
"APPLY LANGUAGE", "भाषा लागू करें", "भाषा लागू करा",
"ભાષા લાગુ કરો", "ভাষা প্রয়োগ করুন", "மொழியைப் பயன்படுத்தவும்",
"భాషను వర్తింపజేయండి", "ಭಾಷೆಯನ್ನು ಅನ್ವಯಿಸಿ",
"ഭാഷ പ്രയോഗിക്കുക", "ਭਾਸ਼ਾ ਲਾਗੂ ਕਰੋ", "زبان لاگو کریں",
"ଭାଷା ପ୍ରୟୋଗ କରନ୍ତୁ"
),
"back_dashboard" to arrayOf(
"← BACK TO DASHBOARD", "← डैशबोर्ड पर वापस जाएँ",
"← डॅशबोर्डवर परत जा", "← ડેશબોર્ડ પર પાછા જાઓ",
"← ড্যাশবোর্ডে ফিরে যান", "← டாஷ்போர்டுக்குத் திரும்பு",
"← డాష్‌బోర్డ్‌కు తిరిగి వెళ్ళండి", "← ಡ್ಯಾಶ್‌ಬೋರ್ಡ್‌ಗೆ ಹಿಂತಿರುಗಿ",
"← ഡാഷ്ബോർഡിലേക്ക് മടങ്ങുക", "← ਡੈਸ਼ਬੋਰਡ ਤੇ ਵਾਪਸ ਜਾਓ",
"← ڈیش بورڈ پر واپس جائیں", "← ଡ୍ୟାସବୋର୍ଡକୁ ଫେରନ୍ତୁ"
),
"today_transactions" to arrayOf(
"Today's Transactions", "आज के लेनदेन",
"आजचे व्यवहार", "આજના વ્યવહારો",
"আজকের লেনদেন", "இன்றைய பரிவர்த்தனைகள்",
"నేటి లావాదేవీలు", "ಇಂದಿನ ವಹಿವಾಟುಗಳು",
"ഇന്നത്തെ ഇടപാടുകൾ", "ਅੱਜ ਦੇ ਲੈਣ-ਦੇਣ",
"آج کے لین دین", "ଆଜିର କାରବାର"
),

"weekly_received" to arrayOf(
"This Week Received", "इस सप्ताह प्राप्त",
"या आठवड्यात मिळालेले", "આ અઠવાડિયે મળેલ",
"এই সপ্তাহে প্রাপ্ত", "இந்த வாரம் பெறப்பட்டது",
"ఈ వారం అందినవి", "ಈ ವಾರ ಸ್ವೀಕರಿಸಿದ",
"ഈ ആഴ്ച ലഭിച്ചത്", "ਇਸ ਹਫ਼ਤੇ ਪ੍ਰਾਪਤ",
"اس ہفتے موصول", "ଏହି ସପ୍ତାହରେ ପ୍ରାପ୍ତ"
),

"weekly_sent" to arrayOf(
"This Week Sent", "इस सप्ताह भेजे",
"या आठवड्यात पाठवलेले", "આ અઠવાડિયે મોકલેલ",
"এই সপ্তাহে পাঠানো", "இந்த வாரம் அனுப்பியது",
"ఈ వారం పంపినవి", "ಈ ವಾರ ಕಳುಹಿಸಿದ",
"ഈ ആഴ്ച അയച്ചത്", "ਇਸ ਹਫ਼ਤੇ ਭੇਜੇ",
"اس ہفتے بھیجی", "ଏହି ସପ୍ତାହରେ ପଠାଯାଇଛି"
),

"weekly_transactions" to arrayOf(
"Weekly Transactions", "साप्ताहिक लेनदेन",
"साप्ताहिक व्यवहार", "સાપ્તાહિક વ્યવહારો",
"সাপ্তাহিক লেনদেন", "வாராந்திர பரிவர்த்தனைகள்",
"వారపు లావాదేవీలు", "ವಾರದ ವಹಿವಾಟುಗಳು",
"പ്രതിവാര ഇടപാടുകൾ", "ਹਫ਼ਤਾਵਾਰੀ ਲੈਣ-ਦੇਣ",
"ہفتہ وار لین دین", "ସାପ୍ତାହିକ କାରବାର"
),

"monthly_received" to arrayOf(
"This Month Received", "इस महीने प्राप्त",
"या महिन्यात मिळालेले", "આ મહિને મળેલ",
"এই মাসে প্রাপ্ত", "இந்த மாதம் பெறப்பட்டது",
"ఈ నెల అందినవి", "ಈ ತಿಂಗಳು ಸ್ವೀಕರಿಸಿದ",
"ഈ മാസം ലഭിച്ചത്", "ਇਸ ਮਹੀਨੇ ਪ੍ਰਾਪਤ",
"اس ماہ موصول", "ଏହି ମାସରେ ପ୍ରାପ୍ତ"
),

"monthly_sent" to arrayOf(
"This Month Sent", "इस महीने भेजे",
"या महिन्यात पाठवलेले", "આ મહિને મોકલેલ",
"এই মাসে পাঠানো", "இந்த மாதம் அனுப்பியது",
"ఈ నెల పంపినవి", "ಈ ತಿಂಗಳು ಕಳುಹಿಸಿದ",
"ഈ മാസം അയച്ചത്", "ਇਸ ਮਹੀਨੇ ਭੇਜੇ",
"اس ماہ بھیجی", "ଏହି ମାସରେ ପଠାଯାଇଛି"
),

"monthly_transactions" to arrayOf(
"Monthly Transactions", "मासिक लेनदेन",
"मासिक व्यवहार", "માસિક વ્યવહારો",
"মাসিক লেনদেন", "மாதாந்திர பரிவர்த்தனைகள்",
"నెలవారీ లావాదేవీలు", "ಮಾಸಿಕ ವಹಿವಾಟುಗಳು",
"പ്രതിമാസ ഇടപാടുകൾ", "ਮਹੀਨਾਵਾਰ ਲੈਣ-ਦੇਣ",
"ماہانہ لین دین", "ମାସିକ କାରବାର"
),
"checking_access" to arrayOf(
"Checking notification access...",
"नोटिफिकेशन अनुमति जाँची जा रही है...",
"नोटिफिकेशन परवानगी तपासत आहे...",
"નોટિફિકેશન ઍક્સેસ તપાસી રહ્યા છીએ...",
"বিজ্ঞপ্তি অ্যাক্সেস পরীক্ষা করা হচ্ছে...",
"அறிவிப்பு அனுமதி சரிபார்க்கப்படுகிறது...",
"నోటిఫికేషన్ అనుమతిని తనిఖీ చేస్తోంది...",
"ಅಧಿಸೂಚನೆ ಅನುಮತಿಯನ್ನು ಪರಿಶೀಲಿಸಲಾಗುತ್ತಿದೆ...",
"അറിയിപ്പ് അനുമതി പരിശോധിക്കുന്നു...",
"ਨੋਟੀਫਿਕੇਸ਼ਨ ਇਜਾਜ਼ਤ ਦੀ ਜਾਂਚ ਹੋ ਰਹੀ ਹੈ...",
"نوٹیفکیشن کی اجازت چیک کی جا رہی ہے...",
"ବିଜ୍ଞପ୍ତି ଅନୁମତି ଯାଞ୍ଚ ହେଉଛି..."
),

"clear_history_title" to arrayOf(
"Clear Payment History?",
"भुगतान इतिहास मिटाएँ?",
"पेमेंट इतिहास साफ करायचा?",
"ચુકવણી ઇતિહાસ સાફ કરવો છે?",
"পেমেন্ট ইতিহাস মুছবেন?",
"பரிவர்த்தனை வரலாற்றை அழிக்கவா?",
"చెల్లింపు చరిత్రను తొలగించాలా?",
"ಪಾವತಿ ಇತಿಹಾಸ ಅಳಿಸಬೇಕೇ?",
"പേയ്മെന്റ് ചരിത്രം മായ്ക്കണോ?",
"ਭੁਗਤਾਨ ਇਤਿਹਾਸ ਸਾਫ਼ ਕਰਨਾ ਹੈ?",
"ادائیگی کی ہسٹری صاف کریں؟",
"ପେମେଣ୍ଟ ଇତିହାସ ସଫା କରିବେ?"
),

"clear_history_message" to arrayOf(
"This will permanently delete locally stored payment records.",
"इससे फोन में सेव भुगतान रिकॉर्ड हमेशा के लिए मिट जाएँगे।",
"यामुळे फोनमध्ये सेव्ह केलेले पेमेंट रेकॉर्ड कायमचे हटतील.",
"આથી ફોનમાં સેવ કરેલા ચુકવણી રેકોર્ડ કાયમી કાઢી નાખવામાં આવશે.",
"এতে ফোনে সংরক্ষিত পেমেন্ট রেকর্ড স্থায়ীভাবে মুছে যাবে।",
"இதனால் சேமிக்கப்பட்ட பரிவர்த்தனை பதிவுகள் நிரந்தரமாக நீக்கப்படும்.",
"ఇది ఫోన్‌లో సేవ్ చేసిన చెల్లింపు రికార్డులను శాశ్వతంగా తొలగిస్తుంది.",
"ಇದು ಫೋನ್‌ನಲ್ಲಿ ಉಳಿಸಿದ ಪಾವತಿ ದಾಖಲೆಗಳನ್ನು ಶಾಶ್ವತವಾಗಿ ಅಳಿಸುತ್ತದೆ.",
"ഇത് ഫോണിൽ സൂക്ഷിച്ച പേയ്മെന്റ് രേഖകൾ സ്ഥിരമായി ഇല്ലാതാക്കും.",
"ਇਸ ਨਾਲ ਫੋਨ ਵਿੱਚ ਸੇਵ ਭੁਗਤਾਨ ਰਿਕਾਰਡ ਪੱਕੇ ਤੌਰ 'ਤੇ ਮਿਟ ਜਾਣਗੇ।",
"اس سے فون میں محفوظ ادائیگی کے ریکارڈ مستقل طور پر حذف ہو جائیں گے۔",
"ଏହା ଫୋନରେ ସଞ୍ଚିତ ପେମେଣ୍ଟ ରେକର୍ଡ ସ୍ଥାୟୀ ଭାବେ ହଟାଇଦେବ।"
),

"cancel" to arrayOf(
"Cancel", "रद्द करें", "रद्द करा", "રદ કરો",
"বাতিল", "ரத்துசெய்", "రద్దు చేయండి", "ರದ್ದುಮಾಡಿ",
"റദ്ദാക്കുക", "ਰੱਦ ਕਰੋ", "منسوخ کریں", "ବାତିଲ କରନ୍ତୁ"
),

"clear" to arrayOf(
"Clear", "मिटाएँ", "साफ करा", "સાફ કરો",
"মুছুন", "அழிக்கவும்", "తొలగించండి", "ಅಳಿಸಿ",
"മായ്ക്കുക", "ਸਾਫ਼ ਕਰੋ", "صاف کریں", "ସଫା କରନ୍ତୁ"
),

"history_cleared" to arrayOf(
"Payment history cleared", "भुगतान इतिहास मिटा दिया गया",
"पेमेंट इतिहास साफ केला", "ચુકવણી ઇતિહાસ સાફ થયો",
"পেমেন্ট ইতিহাস মুছে ফেলা হয়েছে",
"பரிவர்த்தனை வரலாறு அழிக்கப்பட்டது",
"చెల్లింపు చరిత్ర తొలగించబడింది",
"ಪಾವತಿ ಇತಿಹಾಸ ಅಳಿಸಲಾಗಿದೆ",
"പേയ്മെന്റ് ചരിത്രം മായ്ച്ചു",
"ਭੁਗਤਾਨ ਇਤਿਹਾਸ ਸਾਫ਼ ਕੀਤਾ ਗਿਆ",
"ادائیگی کی ہسٹری صاف کر دی گئی",
"ପେମେଣ୍ଟ ଇତିହାସ ସଫା ହୋଇଛି"
)
)

private fun tr(key: String): String {  
    val index = languageCodes.indexOf(  
        prefs.getString("app_language", "en")  
    ).coerceAtLeast(0)  

    return translations[key]?.getOrNull(index) ?: key  
}  

override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    window.statusBarColor = navy
    window.navigationBarColor = navy

    if (intent?.data != null) {
        handleAuthCallback(intent.data!!)
        return
    }

    val sessionExists = loadAuthSession()

    if (sessionExists) {
        refreshAuthSession { success, message ->
            if (success) {

    checkMyPayAlertAccess { access, error ->

        if (access == null) {

            createAuthScreen()

            Toast.makeText(
                this,
                "Access verification failed. Please login again. ${error ?: ""}",
                Toast.LENGTH_LONG
            ).show()

        } else if (access.optBoolean("access_allowed", false)) {

            createDashboard()

        } else {

            createSubscriptionScreen()

            Toast.makeText(
                this,
                "Your Trial or Subscription has expired. Please select a plan.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

} else {

    createAuthScreen()

    Toast.makeText(
        this,
        message,
        Toast.LENGTH_LONG
    ).show()
}
        }
    } else {
        createAuthScreen()
    }
}

override fun onNewIntent(intent: Intent) {  
super.onNewIntent(intent)  
setIntent(intent)  

intent.data?.let {  
    handleAuthCallback(it)  
}  
}  

override fun onResume() {
    super.onResume()

    if (
        authAccessToken != null &&
        !showingSettings &&
        ::historyLayout.isInitialized
    ) {
        validateDeviceSession()
        updateDashboard()
    }
}

private fun handleAuthCallback(uri: Uri) {  
val fragment = uri.fragment ?: ""  
val params = Uri.parse("https://callback.local/?$fragment")  

val error = params.getQueryParameter("error_description")  
    ?: params.getQueryParameter("error")  

if (error != null) {  
    runOnUiThread {  
        Toast.makeText(  
            this,  
            "Verification failed: $error",  
            Toast.LENGTH_LONG  
        ).show()  
        createAuthScreen()  
    }  
    return  
}  

val accessToken = params.getQueryParameter("access_token")  
val refreshToken = params.getQueryParameter("refresh_token")  
val type = params.getQueryParameter("type")  

if (accessToken.isNullOrBlank() || refreshToken.isNullOrBlank()) {  
    runOnUiThread {  
        Toast.makeText(  
            this,  
            "Invalid authentication link. Please try again.",  
            Toast.LENGTH_LONG  
        ).show()  
        createAuthScreen()  
    }  
    return  
}  

thread {  
    try {  
        val url = URL("$supabaseUrl/auth/v1/user")  
        val connection = url.openConnection() as HttpURLConnection  

        connection.requestMethod = "GET"  
        connection.setRequestProperty("apikey", supabaseAnonKey)  
        connection.setRequestProperty(  
            "Authorization",  
            "Bearer $accessToken"  
        )  

        val responseCode = connection.responseCode  

        if (responseCode in 200..299) {  
            val response = connection.inputStream  
                .bufferedReader()  
                .use { it.readText() }  

            val user = JSONObject(response)  

            authAccessToken = accessToken  
            authRefreshToken = refreshToken  
            authUserId = user.optString("id")  
            currentUsername = user.optJSONObject("user_metadata")  
                ?.optString("username")  

            saveAuthSession()  

            runOnUiThread {  
                if (type == "recovery") {  
                    createPasswordResetScreen()  
                } else {  
                    Toast.makeText(  
                        this,  
                        "Email verified successfully!",  
                        Toast.LENGTH_LONG  
                    ).show()  
                    createDashboard()  
                }  
            }  
        } else {  
            runOnUiThread {  
                Toast.makeText(  
                    this,  
                    "Authentication verification failed.",  
                    Toast.LENGTH_LONG  
                ).show()  
                createAuthScreen()  
            }  
        }  

        connection.disconnect()  

    } catch (e: Exception) {  
        runOnUiThread {  
            Toast.makeText(  
                this,  
                "Connection error. Please try again.",  
                Toast.LENGTH_LONG  
            ).show()  
        }  
    }  
}  
}  

// =====================================
// PAYALERT AI AUTHENTICATION SCREEN
// =====================================

private var authScreenMode = "LOGIN"

private fun createAuthScreen() {

    showingSettings = true

    val root = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        setPadding(dp(22), dp(20), dp(22), dp(20))
        setBackgroundColor(pageBackground)
    }

    val scroll = ScrollView(this)

    val content = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
    }

    content.addView(
        label("PAYALERT AI", 30f, navy, true).apply {
            gravity = Gravity.CENTER
        }
    )

    content.addView(
        label(
            "SMART PAYMENT MONITORING",
            12f,
            mutedText,
            true
        ).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(5), 0, dp(25))
        }
    )

    val loginButton = actionButton("LOGIN", blue)
    val signupButton = actionButton("CREATE ACCOUNT", green)

    content.addView(loginButton)
    content.addView(signupButton)

    loginButton.setOnClickListener {
        authScreenMode = "LOGIN"
        createLoginForm()
    }

    signupButton.setOnClickListener {
        authScreenMode = "SIGNUP"
        createSignupForm()
    }

    content.addView(
        label(
            "Secure account access with Username and Password",
            12f,
            mutedText
        ).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(20), 0, 0)
        }
    )

    scroll.addView(content)
    root.addView(scroll)

    setContentView(root)
}


// =====================================
// LOGIN FORM
// =====================================

private fun createLoginForm() {

    showingSettings = true

    val root = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(22), dp(30), dp(22), dp(20))
        setBackgroundColor(pageBackground)
    }

    val scroll = ScrollView(this)

    val content = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
    }

    content.addView(
        label("WELCOME BACK", 26f, navy, true)
    )

    content.addView(
        label("Login to your PayAlert AI account", 13f, mutedText)
    )

    val username = EditText(this).apply {
        hint = "Username"
        setSingleLine(true)
    }

    val password = EditText(this).apply {
        hint = "Password"
        setSingleLine(true)
        inputType = 129
    }

    content.addView(username)
    content.addView(password)

    val login = actionButton("LOGIN", blue)

    login.setOnClickListener {

        val user = username.text.toString().trim()
        val pass = password.text.toString()

        if (!user.matches(Regex("^[A-Za-z0-9_]{3,20}$"))) {
            username.error = "Enter a valid username"
            return@setOnClickListener
        }

        if (pass.isBlank()) {
            password.error = "Enter password"
            return@setOnClickListener
        }

        login.isEnabled = false
        login.text = "PLEASE WAIT..."

        loginWithUsername(user, pass) { success, message ->

            login.isEnabled = true
            login.text = "LOGIN"

            if (success) {

    login.isEnabled = false
    login.text = "CHECKING ACCESS..."

    checkMyPayAlertAccess { access, error ->

        login.isEnabled = true
        login.text = "LOGIN"

        if (access == null) {

            Toast.makeText(
                this,
                "Access verification failed: ${error ?: "Please try again"}",
                Toast.LENGTH_LONG
            ).show()

        } else if (access.optBoolean("access_allowed", false)) {

            Toast.makeText(
                this,
                "Login successful",
                Toast.LENGTH_SHORT
            ).show()

            createDashboard()

        } else {

            Toast.makeText(
                this,
                "Your Trial or Subscription has expired. Please select a plan.",
                Toast.LENGTH_LONG
            ).show()

            createSubscriptionScreen()
        }
    }

} else {

    Toast.makeText(
        this,
        message,
        Toast.LENGTH_SHORT
    ).show()
}
        }
    }

    content.addView(login)

    val forgot = actionButton("FORGOT PASSWORD?", navy)

    forgot.setOnClickListener {
        createForgotPasswordScreen()
    }

    content.addView(forgot)

    val back = actionButton("← BACK", navy)

    back.setOnClickListener {
        createAuthScreen()
    }

    content.addView(back)

    scroll.addView(content)
    root.addView(scroll)

    setContentView(root)
}


// =====================================
// SIGNUP FORM
// =====================================

private fun createSignupForm() {

    showingSettings = true

    val root = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(22), dp(25), dp(22), dp(20))
        setBackgroundColor(pageBackground)
    }

    val scroll = ScrollView(this)

    val content = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
    }

    content.addView(
        label("CREATE ACCOUNT", 25f, navy, true)
    )

    val username = EditText(this).apply {
        hint = "Choose Username"
        setSingleLine(true)
    }

    val email = EditText(this).apply {
        hint = "Email Address"
        inputType = 33
        setSingleLine(true)
    }

    val password = EditText(this).apply {
        hint = "Password (minimum 8 characters)"
        inputType = 129
        setSingleLine(true)
    }

    val confirmPassword = EditText(this).apply {
        hint = "Confirm Password"
        inputType = 129
        setSingleLine(true)
    }

    content.addView(username)
    content.addView(email)
    content.addView(password)
    content.addView(confirmPassword)

    val signup = actionButton("CREATE ACCOUNT", green)

    signup.setOnClickListener {

        val user = username.text.toString().trim()
        val mail = email.text.toString().trim()
        val pass = password.text.toString()
        val confirm = confirmPassword.text.toString()

        if (!user.matches(Regex("^[A-Za-z0-9_]{3,20}$"))) {
            username.error = "3-20 letters, numbers or underscore"
            return@setOnClickListener
        }

        if (!android.util.Patterns.EMAIL_ADDRESS
                .matcher(mail).matches()) {
            email.error = "Enter valid email"
            return@setOnClickListener
        }

        if (pass.length < 8) {
            password.error = "Minimum 8 characters required"
            return@setOnClickListener
        }

        if (pass != confirm) {
            confirmPassword.error = "Passwords do not match"
            return@setOnClickListener
        }

        signup.isEnabled = false
        signup.text = "PLEASE WAIT..."

        signupWithUsername(user, mail, pass) { success, message ->

            signup.isEnabled = true
            signup.text = "CREATE ACCOUNT"

            Toast.makeText(
                this,
                message,
                Toast.LENGTH_LONG
            ).show()

            if (success) {
                createLoginForm()
            }
        }
    }

    content.addView(signup)

    val back = actionButton("← BACK TO LOGIN", navy)

    back.setOnClickListener {
        createLoginForm()
    }

    content.addView(back)

    scroll.addView(content)
    root.addView(scroll)

    setContentView(root)
}


// =====================================
// FORGOT PASSWORD SCREEN
// =====================================

private fun createForgotPasswordScreen() {

    showingSettings = true

    val root = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(22), dp(30), dp(22), dp(20))
        setBackgroundColor(pageBackground)
    }

    val content = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
    }

    content.addView(
        label("FORGOT PASSWORD", 25f, navy, true)
    )

    content.addView(
        label(
            "Enter your registered username. Password reset instructions will be sent to your registered email.",
            14f,
            mutedText
        )
    )

    val username = EditText(this).apply {
        hint = "Registered Username"
        setSingleLine(true)
    }

    content.addView(username)

    val submit = actionButton("SEND RESET EMAIL", blue)

    submit.setOnClickListener {

        val user = username.text.toString().trim()

        if (!user.matches(Regex("^[A-Za-z0-9_]{3,20}$"))) {
            username.error = "Enter valid username"
            return@setOnClickListener
        }

        submit.isEnabled = false
        submit.text = "PLEASE WAIT..."

        forgotPassword(user) { success, message ->

            submit.isEnabled = true
            submit.text = "SEND RESET EMAIL"

            Toast.makeText(
                this,
                message,
                Toast.LENGTH_LONG
            ).show()
        }
    }

    content.addView(submit)

    val back = actionButton("← BACK TO LOGIN", navy)

    back.setOnClickListener {
        createLoginForm()
    }

    content.addView(back)

    root.addView(content)
    setContentView(root)
}


// =====================================
// NEW PASSWORD SCREEN
// =====================================

private fun createPasswordResetScreen() {

    showingSettings = true

    val root = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(22), dp(30), dp(22), dp(20))
        setBackgroundColor(pageBackground)
    }

    val content = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
    }

    content.addView(
        label("SET NEW PASSWORD", 25f, navy, true)
    )

    val password = EditText(this).apply {
        hint = "New Password"
        inputType = 129
        setSingleLine(true)
    }

    val confirm = EditText(this).apply {
        hint = "Confirm New Password"
        inputType = 129
        setSingleLine(true)
    }

    content.addView(password)
    content.addView(confirm)

    val update = actionButton("UPDATE PASSWORD", green)

    update.setOnClickListener {

        val pass = password.text.toString()
        val confirmPass = confirm.text.toString()

        if (pass.length < 8) {
            password.error = "Minimum 8 characters required"
            return@setOnClickListener
        }

        if (pass != confirmPass) {
            confirm.error = "Passwords do not match"
            return@setOnClickListener
        }

        update.isEnabled = false
        update.text = "UPDATING..."

        thread {
            var connection: HttpURLConnection? = null

            try {
                val url = URL("$supabaseUrl/auth/v1/user")

                connection = url.openConnection()
                    as HttpURLConnection

                connection.requestMethod = "PUT"
                connection.connectTimeout = 15000
                connection.readTimeout = 15000
                connection.doOutput = true

                connection.setRequestProperty(
                    "Content-Type",
                    "application/json"
                )

                connection.setRequestProperty(
                    "apikey",
                    supabaseAnonKey
                )

                connection.setRequestProperty(
                    "Authorization",
                    "Bearer ${authAccessToken ?: ""}"
                )

                val body = JSONObject().apply {
                    put("password", pass)
                }

                OutputStreamWriter(connection.outputStream).use {
                    it.write(body.toString())
                }

                val code = connection.responseCode

                runOnUiThread {

                    update.isEnabled = true
                    update.text = "UPDATE PASSWORD"

                    if (code in 200..299) {

                        clearAuthSession()

                        Toast.makeText(
                            this,
                            "Password updated successfully. Please login.",
                            Toast.LENGTH_LONG
                        ).show()

                        createLoginForm()

                    } else {
                        Toast.makeText(
                            this,
                            "Password update failed. Please request a new reset link.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }

            } catch (e: Exception) {

                runOnUiThread {
                    update.isEnabled = true
                    update.text = "UPDATE PASSWORD"

                    Toast.makeText(
                        this,
                        "Network error. Please try again.",
                        Toast.LENGTH_LONG
                    ).show()
                }

            } finally {
                connection?.disconnect()
            }
        }
    }

    content.addView(update)

    root.addView(content)
    setContentView(root)
}

private fun createDashboard() {  

    showingSettings = false  

    val root = LinearLayout(this).apply {  
        orientation = LinearLayout.VERTICAL  
        setBackgroundColor(pageBackground)  
    }  

    val scroll = ScrollView(this)  

    val content = LinearLayout(this).apply {  
        orientation = LinearLayout.VERTICAL  
        setPadding(dp(17), dp(15), dp(17), dp(25))  
    }  

    val header = LinearLayout(this).apply {  
        orientation = LinearLayout.VERTICAL  
        gravity = Gravity.CENTER  
        setPadding(dp(20), dp(27), dp(20), dp(27))  
        background = gradient(navy, blue, 22)  
    }  

    header.addView(  
        label("PAYALERT AI", 27f, Color.WHITE, true)  
    )  

    header.addView(  
        label("VERSION 1.0", 11f, Color.WHITE, true)  
    )  

    header.addView(  
        label(  
            "SMART PAYMENT MONITORING",  
            12f,  
            Color.WHITE  
        )  
    )  

    content.addView(header)  

    content.addView(sectionTitle(tr("dashboard")))  

    val actionRow = horizontalRow()  

    val refreshButton = actionButton(  
        "↻ " + tr("refresh") + " APP",  
        blue  
    )  

    refreshButton.setOnClickListener {  
        recreate()  
    }  

    val settingsButton = actionButton(  
        "⚙ " + tr("settings"),  
        navy  
    )  

    settingsButton.setOnClickListener {  
        createSettingsScreen()  
    }  

    // ONLINE UPDATE BUTTON

val updateButton = actionButton(
    "UPDATE",
    android.graphics.Color.parseColor("#16A34A")
)

updateButton.setOnClickListener {
    checkForAppUpdate(updateButton)
}

        addWeightedCard(actionRow, refreshButton)
    addWeightedCard(actionRow, settingsButton)
    addWeightedCard(actionRow, updateButton)

    content.addView(actionRow)
    loadSubscriptionNotification(content)

// PAYALERT ADMIN ACCESS CHECK

Thread {

    var adminAccess = false

    try {

        val url = java.net.URL(
            "$supabaseUrl/rest/v1/rpc/is_payalert_admin"
        )

        val connection =
            url.openConnection() as java.net.HttpURLConnection

        connection.requestMethod = "POST"
        connection.doOutput = true

        connection.setRequestProperty(
            "apikey",
            supabaseAnonKey
        )

        connection.setRequestProperty(
            "Authorization",
            "Bearer ${authAccessToken.orEmpty()}"
        )

        connection.setRequestProperty(
            "Content-Type",
            "application/json"
        )

        connection.outputStream.use {
            it.write("{}".toByteArray())
        }

        if (connection.responseCode in 200..299) {

            val response = connection.inputStream
                .bufferedReader()
                .use { it.readText() }

            adminAccess = response.trim() == "true"
        }

        connection.disconnect()

    } catch (e: Exception) {

        android.util.Log.e(
            "PayAlertAI",
            "Admin verification failed",
            e
        )
    }

    runOnUiThread {

        if (adminAccess) {

            val adminButton = actionButton(
                "🛡 ADMIN PANEL",
                green
            )

            adminButton.setOnClickListener {
                createAdminPanel()
            }

            content.addView(adminButton)
        }
    }

}.start()
    // Subscription Button

val subscriptionButton = actionButton(
"💎 SUBSCRIPTION PLANS",
blue
)

subscriptionButton.setOnClickListener {
createSubscriptionScreen()
}

content.addView(
subscriptionButton,
LinearLayout.LayoutParams(
ViewGroup.LayoutParams.MATCH_PARENT,
dp(48)
).apply {
setMargins(0, dp(12), 0, dp(5))
}
)



// LOGOUT BUTTON

val logoutButton = actionButton(
    "🚪 LOGOUT",
    red
)

logoutButton.setOnClickListener {

    android.app.AlertDialog.Builder(this)
        .setTitle("PayAlert AI")
        .setMessage("Are you sure you want to logout?")
        .setNegativeButton("CANCEL", null)
        .setPositiveButton("LOGOUT") { _, _ ->

            val prefs = getSharedPreferences(
                "PayAlertAI",
                MODE_PRIVATE
            )

            prefs.edit()
                .remove("auth_session_data")
                .remove("auth_session_iv")
                .apply()

            authAccessToken = null
            authRefreshToken = null
            authUserId = ""
            currentUsername = ""

            createAuthScreen()

            Toast.makeText(
                this,
                "Logout Successful",
                Toast.LENGTH_SHORT
            ).show()
        }
        .show()
}

content.addView(
    logoutButton,
    LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        dp(48)
    ).apply {
        setMargins(0, dp(12), 0, dp(10))
    }
)

val reportButton = actionButton(  
        "📊 " + tr("reports"),  
        green  
    )  

    reportButton.setOnClickListener {  
        createReportsScreen()  
    }  

    content.addView(  
        reportButton,  
        LinearLayout.LayoutParams(  
            ViewGroup.LayoutParams.MATCH_PARENT,  
            dp(45)  
        ).apply {  
            setMargins(0, dp(12), 0, dp(5))  
        }  
    )  

    content.addView(sectionTitle("Monitoring Status"))  

    val statusCard = card()  

    statusText = label(  
        "Checking notification access...",  
        14f,  
        green,  
        true  
    )  

    statusCard.addView(statusText)  

    val accessButton = actionButton(  
        tr("open_access"),  
        blue  
    )  

    accessButton.setOnClickListener {  
        startActivity(  
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)  
        )  
    }  

    statusCard.addView(accessButton)  
    content.addView(statusCard)  

    content.addView(sectionTitle(tr("total_payments")))  

    totalText = label("₹0.00", 27f, navy, true)  

    val totalCard = card()  
    totalCard.addView(totalText)  
    content.addView(totalCard)  

    val receivedRow = horizontalRow()  

    val receivedCard = smallCard()  
    receivedCard.addView(  
        label(tr("money_received"), 12f, mutedText, true)  
    )  

    receivedText = label("₹0.00", 19f, green, true)  
    receivedCard.addView(receivedText)  

    val sentCard = smallCard()  
    sentCard.addView(  
        label(tr("money_sent"), 12f, mutedText, true)  
    )  

    sentText = label("₹0.00", 19f, red, true)  
    sentCard.addView(sentText)  

    addWeightedCard(receivedRow, receivedCard)  
    addWeightedCard(receivedRow, sentCard)  

    content.addView(receivedRow)  

    val todayRow = horizontalRow()  

    val todayReceivedCard = smallCard()  
    todayReceivedCard.addView(  
        label(tr("today_received"), 12f, mutedText, true)  
    )  

    todayReceivedText = label("₹0.00", 18f, green, true)  
    todayReceivedCard.addView(todayReceivedText)  

    val todaySentCard = smallCard()  
    todaySentCard.addView(  
        label(tr("today_sent"), 12f, mutedText, true)  
    )  

    todaySentText = label("₹0.00", 18f, red, true)  
    todaySentCard.addView(todaySentText)  

    addWeightedCard(todayRow, todayReceivedCard)  
    addWeightedCard(todayRow, todaySentCard)  

    content.addView(todayRow)  

    val countCard = card()  

    countCard.addView(  
        label(tr("total_transactions"), 13f, mutedText, true)  
    )  

    countText = label("0", 22f, blue, true)  
    countCard.addView(countText)  

    content.addView(countCard)  

    content.addView(sectionTitle(tr("recent_transactions")))  

    val historyCard = card()  

    val historyRefresh = actionButton(  
        "↻ " + tr("refresh"),  
        blue  
    )  

    historyRefresh.setOnClickListener {  
        updateDashboard()  
    }  

    historyCard.addView(historyRefresh)  

    historyLayout = LinearLayout(this).apply {  
        orientation = LinearLayout.VERTICAL  
    }  

    historyCard.addView(historyLayout)  
    content.addView(historyCard)  

    val clearButton = actionButton(  
        tr("clear_history"),  
        red  
    )  

    clearButton.setOnClickListener {  
        AlertDialog.Builder(this)  
            .setTitle("Clear Payment History?")  
            .setMessage(  
                "This will permanently delete locally stored payment records."  
            )  
            .setNegativeButton("Cancel", null)  
            .setPositiveButton("Clear") { _, _ ->  
                prefs.edit().remove("payments").apply()  
                updateDashboard()  
                Toast.makeText(  
                    this,  
                    "Payment history cleared",  
                    Toast.LENGTH_SHORT  
                ).show()  
            }  
            .show()  
    }  

    content.addView(  
        clearButton,  
        LinearLayout.LayoutParams(  
            ViewGroup.LayoutParams.MATCH_PARENT,  
            dp(45)  
        ).apply {  
            setMargins(0, dp(12), 0, dp(12))  
        }  
    )  

    content.addView(  
        label(  
            "PAYALERT AI • SMART PAYMENT MONITORING",  
            11f,  
            mutedText,  
            true  
        ).apply {  
            gravity = Gravity.CENTER  
            setPadding(0, dp(15), 0, dp(10))  
        }  
    )  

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


private fun createSubscriptionScreen() {  

val root = LinearLayout(this).apply {  
    orientation = LinearLayout.VERTICAL  
    setBackgroundColor(pageBackground)  
}  

val scroll = ScrollView(this)  

val content = LinearLayout(this).apply {  
    orientation = LinearLayout.VERTICAL  
    setPadding(dp(17), dp(20), dp(17), dp(25))  
}  

val header = LinearLayout(this).apply {  
    orientation = LinearLayout.VERTICAL  
    gravity = Gravity.CENTER  
    setPadding(dp(20), dp(25), dp(20), dp(25))  
    background = gradient(navy, blue, 22)  
}  

header.addView(label("💎 PAYALERT AI", 25f, Color.WHITE, true))  
header.addView(label("CHOOSE YOUR PLAN", 15f, Color.WHITE, true))  
header.addView(label("Unlock Smart Payment Features", 12f, Color.WHITE))  

content.addView(header)  
content.addView(sectionTitle("Choose Billing Period"))  

var yearlySelected = false  

val billingText = label(  
    "MONTHLY SUBSCRIPTION",  
    16f,  
    navy,  
    true  
)  

val billingRow = horizontalRow()  

val monthlyButton = actionButton("MONTHLY", blue)  
val yearlyButton = actionButton("YEARLY 🔥", green)  

addWeightedCard(billingRow, monthlyButton)  
addWeightedCard(billingRow, yearlyButton)  

content.addView(billingRow)  
content.addView(billingText)  

val statusText = label(  
    "Loading subscription plans...",  
    14f,  
    navy,  
    true  
)  

content.addView(statusText)  

val plansContainer = LinearLayout(this).apply {  
    orientation = LinearLayout.VERTICAL  
}  

content.addView(plansContainer)  

var livePlans = JSONArray()  

fun loadPlans() {  

    plansContainer.removeAllViews()  

    billingText.text = if (yearlySelected) {  
        "YEARLY SUBSCRIPTION"  
    } else {  
        "MONTHLY SUBSCRIPTION"  
    }  

    if (livePlans.length() == 0) {  
        statusText.text = "No active subscription plans available."  
        return  
    }  

    statusText.text = "Choose your PayAlert AI plan"  

    for (i in 0 until livePlans.length()) {  

        val plan = livePlans.getJSONObject(i)  

        val planId = plan.optString("id")  
        val name = plan.optString("plan_name", "Plan")  

        val monthly = plan.optDouble("monthly_price", 0.0)  
        val yearly = plan.optDouble("yearly_price", 0.0)  

        val offerEnabled = plan.optBoolean(  
            "yearly_offer_enabled",  
            false  
        )  

        val offerText = plan.optString(  
            "offer_text",  
            "SPECIAL YEARLY OFFER"  
        )  

        val price = if (yearlySelected) yearly else monthly  

        val cardView = card()  
        cardView.orientation = LinearLayout.VERTICAL  

        cardView.addView(  
            label(name, 21f, navy, true)  
        )  

        cardView.addView(  
            label(  
                if (yearlySelected) {  
                    "₹${yearly.toLong()} / YEAR"  
                } else {  
                    "₹${monthly.toLong()} / MONTH"  
                },  
                25f,  
                green,  
                true  
            )  
        )  

        if (yearlySelected && offerEnabled) {  

            val savings = (monthly * 12) - yearly  

            cardView.addView(  
                label(  
                    "🔥 $offerText",  
                    13f,  
                    green,  
                    true  
                )  
            )  

            if (savings > 0) {  
                cardView.addView(  
                    label(  
                        "You Save ₹${savings.toLong()} per year!",  
                        13f,  
                        navy,  
                        true  
                    )  
                )  
            }  
        }  

        val subscribeButton = actionButton(  
            "SUBSCRIBE NOW",  
            blue  
        )  

        subscribeButton.setOnClickListener {

    if (price <= 0) {
        android.widget.Toast.makeText(
            this@MainActivity,
            "Invalid subscription price",
            android.widget.Toast.LENGTH_SHORT
        ).show()
        return@setOnClickListener
    }

    showPaymentForm(
        planId,
        name,
        price,
        if (yearlySelected) "yearly" else "monthly"
    )
}

        cardView.addView(subscribeButton)  

        plansContainer.addView(  
            cardView,  
            LinearLayout.LayoutParams(  
                ViewGroup.LayoutParams.MATCH_PARENT,  
                ViewGroup.LayoutParams.WRAP_CONTENT  
            ).apply {  
                setMargins(0, dp(10), 0, dp(10))  
            }  
        )  
    }  
}  

monthlyButton.setOnClickListener {  
    yearlySelected = false  
    loadPlans()  
}  

yearlyButton.setOnClickListener {  
    yearlySelected = true  
    loadPlans()  
}  

val retryButton = actionButton(  
    "RETRY LOADING PLANS",  
    navy  
)  

retryButton.setOnClickListener {  
    statusText.text = "Loading subscription plans..."  
    plansContainer.removeAllViews()  

    fetchSubscriptionPlans { result, error ->  

        if (result != null) {  
            livePlans = result  
            loadPlans()  
        } else {  
            statusText.text =  
"API ERROR: ${error ?: "Unknown error"}"  
        }  
    }  
}  

content.addView(retryButton)  

val backButton = actionButton(  
    "← BACK TO DASHBOARD",  
    navy  
)  

backButton.setOnClickListener {  
    createDashboard()  
}  

content.addView(backButton)  

scroll.addView(content)  
root.addView(scroll)  

setContentView(root)  

fetchSubscriptionPlans { result, error ->  

    if (result != null) {  
        livePlans = result  
        loadPlans()  
    } else {  
        statusText.text =  
"API ERROR: ${error ?: "Unknown error"}"  
    }  
}  
}

private fun fetchSubscriptionPlans(
callback: (JSONArray?, String?) -> Unit
) {

Thread {  

    var result: JSONArray? = null  
    var errorMessage: String? = null  

    var connection: java.net.HttpURLConnection? = null  

    try {  

        val url = java.net.URL(  
            "https://twdmuluvntdxuvhkopyp.supabase.co/rest/v1/subscription_plans" +  
            "?select=id,plan_code,plan_name,monthly_price,yearly_price,yearly_offer_enabled,offer_text,sort_order" +  
            "&is_active=eq.true&order=sort_order.asc"  
        )  

        connection = url.openConnection()  
            as java.net.HttpURLConnection  

        connection.requestMethod = "GET"  
        connection.connectTimeout = 15000  
        connection.readTimeout = 15000  

        connection.setRequestProperty(  
            "apikey",  
            "sb_publishable_54vGk5z4bpBA6KHt26NERA_X7cX8Cvd"  
        )  

        connection.setRequestProperty(  
            "Accept",  
            "application/json"  
        )  

        val responseCode = connection.responseCode  

        if (responseCode == 200) {  

            val response = connection.inputStream  
                .bufferedReader()  
                .use { it.readText() }  

            result = JSONArray(response)  

        } else {  

            val errorBody = connection.errorStream  
?.bufferedReader()  
?.use { it.readText() }

errorMessage = "HTTP $responseCode: ${errorBody ?: "Unknown error"}"
}

} catch (e: Exception) {  

        errorMessage = e.message ?: "Connection failed"  

    } finally {  

        connection?.disconnect()  
    }  

    runOnUiThread {  
        callback(result, errorMessage)  
    }  

}.start()

}

private fun fetchMySubscription(
    callback: (JSONObject?, String?) -> Unit
) {
    Thread {

        var result: JSONObject? = null
        var errorMessage: String? = null

        var connection: java.net.HttpURLConnection? = null

        try {
            val url = java.net.URL(
                "$supabaseUrl/rest/v1/rpc/get_my_payalert_subscription_details"
            )

            connection = url.openConnection()
                as java.net.HttpURLConnection

            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.connectTimeout = 15000
            connection.readTimeout = 15000

            connection.setRequestProperty(
                "apikey",
                supabaseAnonKey
            )

            connection.setRequestProperty(
                "Authorization",
                "Bearer ${authAccessToken.orEmpty()}"
            )

            connection.setRequestProperty(
                "Content-Type",
                "application/json"
            )

            connection.outputStream.use {
                it.write("{}".toByteArray())
            }

            val responseCode = connection.responseCode

            val response = if (responseCode in 200..299) {
                connection.inputStream.bufferedReader()
                    .use { it.readText() }
            } else {
                connection.errorStream?.bufferedReader()
                    ?.use { it.readText() } ?: ""
            }

            if (responseCode in 200..299) {
                if (response.trim().startsWith("{")) {
                    result = JSONObject(response)
                } else if (response.trim().startsWith("[")) {
                    val array = JSONArray(response)
                    if (array.length() > 0) {
                        result = array.getJSONObject(0)
                    }
                }
            } else {
                errorMessage = "HTTP $responseCode: $response"
            }

        } catch (e: Exception) {
            errorMessage = e.message ?: "Connection failed"
        } finally {
            connection?.disconnect()
        }

        runOnUiThread {
            callback(result, errorMessage)
        }

    }.start()
}

private fun fetchMyTrialStatus(
    callback: (JSONObject?, String?) -> Unit
) {
    Thread {
        var result: JSONObject? = null
        var errorMessage: String? = null
        var connection: java.net.HttpURLConnection? = null

        try {
            val url = java.net.URL(
                "$supabaseUrl/rest/v1/rpc/get_my_payalert_trial_status"
            )

            connection = url.openConnection()
                as java.net.HttpURLConnection

            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.connectTimeout = 15000
            connection.readTimeout = 15000

            connection.setRequestProperty("apikey", supabaseAnonKey)
            connection.setRequestProperty(
                "Authorization",
                "Bearer ${authAccessToken.orEmpty()}"
            )
            connection.setRequestProperty(
                "Content-Type",
                "application/json"
            )

            connection.outputStream.use {
                it.write("{}".toByteArray())
            }

            val code = connection.responseCode

            val response = if (code in 200..299) {
                connection.inputStream.bufferedReader()
                    .use { it.readText() }
            } else {
                connection.errorStream?.bufferedReader()
                    ?.use { it.readText() } ?: ""
            }

            if (code in 200..299) {
                result = JSONObject(response)
            } else {
                errorMessage = "HTTP $code: $response"
            }

        } catch (e: Exception) {
            errorMessage = e.message ?: "Connection failed"
        } finally {
            connection?.disconnect()
        }

        runOnUiThread {
            callback(result, errorMessage)
        }
    }.start()
}

private fun checkMyPayAlertAccess(
    callback: (JSONObject?, String?) -> Unit
) {
    Thread {
        var result: JSONObject? = null
        var errorMessage: String? = null
        var connection: java.net.HttpURLConnection? = null

        try {
            val url = java.net.URL(
                "$supabaseUrl/rest/v1/rpc/check_my_payalert_access"
            )

            connection = url.openConnection()
                as java.net.HttpURLConnection

            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.connectTimeout = 15000
            connection.readTimeout = 15000

            connection.setRequestProperty("apikey", supabaseAnonKey)
            connection.setRequestProperty(
                "Authorization",
                "Bearer ${authAccessToken.orEmpty()}"
            )
            connection.setRequestProperty(
                "Content-Type",
                "application/json"
            )

            connection.outputStream.use {
                it.write("{}".toByteArray())
            }

            val code = connection.responseCode

            val response = if (code in 200..299) {
                connection.inputStream.bufferedReader()
                    .use { it.readText() }
            } else {
                connection.errorStream?.bufferedReader()
                    ?.use { it.readText() } ?: ""
            }

            if (code in 200..299) {
                result = JSONObject(response)
            } else {
                errorMessage = "HTTP $code: $response"
            }

        } catch (e: Exception) {
            errorMessage = e.message ?: "Access verification failed"
        } finally {
            connection?.disconnect()
        }

        runOnUiThread {
            callback(result, errorMessage)
        }
    }.start()
}

private fun loadSubscriptionNotification(
    content: LinearLayout
) {

    val card = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(15), dp(14), dp(15), dp(14))
        background = gradient(navy, blue, 16)
    }

    content.addView(
        card,
        LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            setMargins(0, dp(12), 0, dp(12))
        }
    )

    fun showHeader() {
        card.removeAllViews()

        card.addView(
            label(
                "🔔 SUBSCRIPTION STATUS",
                17f,
                Color.WHITE,
                true
            )
        )
    }

    fun formatExpiry(rawExpiry: String): String {
        return try {
            val datePart = rawExpiry.take(10)

            val date = java.text.SimpleDateFormat(
                "yyyy-MM-dd",
                java.util.Locale.ENGLISH
            ).parse(datePart)

            java.text.SimpleDateFormat(
                "dd MMMM yyyy",
                java.util.Locale.ENGLISH
            ).format(date!!)
        } catch (e: Exception) {
            rawExpiry
        }
    }

    showHeader()

    card.addView(
        label(
            "Checking subscription...",
            13f,
            Color.WHITE
        )
    )

    // FIRST CHECK: PAID SUBSCRIPTION

    fetchMySubscription { subscription, error ->

        val paidStatus = subscription?.optString(
            "subscription_status",
            "unknown"
        ) ?: "unknown"

        val paidDays = subscription?.optInt(
            "days_remaining",
            0
        ) ?: 0

        if (
            subscription != null &&
            paidStatus.equals("active", true) &&
            paidDays > 0
        ) {

            showHeader()

            val planName = subscription.optString(
                "plan_name",
                "Subscription"
            )

            val billing = when (
                subscription.optString(
                    "billing_period",
                    ""
                ).lowercase()
            ) {
                "monthly" -> "Monthly"
                "yearly" -> "Yearly"
                else -> "N/A"
            }

            val expiry = formatExpiry(
                subscription.optString("expires_at", "")
            )

            val amount = subscription.optString(
                "amount",
                "0"
            )

            card.addView(
                label(
                    "Plan: $planName",
                    14f,
                    Color.WHITE,
                    true
                )
            )

            card.addView(
                label(
                    "Amount: ₹$amount",
                    14f,
                    Color.WHITE
                )
            )

            card.addView(
                label(
                    "Billing: $billing",
                    14f,
                    Color.WHITE
                )
            )

            card.addView(
                label(
                    "Days Remaining: $paidDays",
                    14f,
                    Color.WHITE
                )
            )

            card.addView(
                label(
                    "Status: ACTIVE",
                    14f,
                    Color.WHITE,
                    true
                )
            )

            card.addView(
                label(
                    "Valid Until: $expiry",
                    14f,
                    Color.WHITE
                )
            )

        } else {

            // SECOND CHECK: FREE TRIAL

            fetchMyTrialStatus { trial, trialError ->

                showHeader()

                if (
                    trial != null &&
                    trial.optBoolean("trial_active", false)
                ) {

                    val trialDays = trial.optInt(
                        "days_remaining",
                        0
                    )

                    val trialExpiry = formatExpiry(
                        trial.optString("expires_at", "")
                    )

                    card.addView(
                        label(
                            "Plan: FREE TRIAL",
                            15f,
                            Color.WHITE,
                            true
                        )
                    )

                    card.addView(
                        label(
                            "Days Remaining: $trialDays",
                            15f,
                            Color.WHITE,
                            true
                        )
                    )

                    card.addView(
                        label(
                            "Status: TRIAL ACTIVE",
                            14f,
                            Color.WHITE,
                            true
                        )
                    )

                    card.addView(
                        label(
                            "Valid Until: $trialExpiry",
                            14f,
                            Color.WHITE
                        )
                    )

                } else {

                    card.addView(
                        label(
                            "Your subscription or free trial has expired.",
                            14f,
                            Color.WHITE,
                            true
                        )
                    )

                    card.addView(
                        label(
                            "Please upgrade your plan to continue.",
                            14f,
                            Color.WHITE
                        )
                    )
                }
            }
        }
    }
}

private fun updateDashboard() {  

    if (!::historyLayout.isInitialized) return  

    val enabledListeners =  
        Settings.Secure.getString(  
            contentResolver,  
            "enabled_notification_listeners"  
        )  

    val monitoringActive =  
        enabledListeners?.contains(packageName) == true  

    statusText.text = if (monitoringActive) {  
        tr("payment_monitoring")  
    } else {  
        tr("access_required")  
    }  

    statusText.setTextColor(  
        if (monitoringActive) green else red  
    )  

    val payments = try {  
        JSONArray(  
            prefs.getString("payments", "[]") ?: "[]"  
        )  
    } catch (_: Exception) {  
        JSONArray()  
    }  

    var total = 0.0  
    var received = 0.0  
    var sent = 0.0  
    var todayReceived = 0.0  
    var todaySent = 0.0  

    val today = SimpleDateFormat(  
        "dd-MM-yyyy",  
        Locale.getDefault()  
    ).format(Date())  

    for (i in 0 until payments.length()) {  

        val item = payments.optJSONObject(i) ?: continue  

        val amount = item.optString("amount")  
            .replace(",", "")  
            .replace("₹", "")  
            .toDoubleOrNull() ?: 0.0  

        val type = item.optString("type")  
        val date = item.optString("date")  

        total += amount  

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
    countText.text = payments.length().toString()  

    historyLayout.removeAllViews()  

    if (payments.length() == 0) {  

        val emptyCard = card()  

        emptyCard.addView(  
            label(  
                tr("no_transactions"),  
                16f,  
                darkText,  
                true  
            )  
        )  

        emptyCard.addView(  
            label(  
                "Your payment notifications will appear here.",  
                12f,  
                mutedText  
            )  
        )  

        historyLayout.addView(emptyCard)  
        return  
    }  

    for (i in payments.length() - 1 downTo 0) {  

        val item = payments.optJSONObject(i) ?: continue  

        val type = item.optString("type")  
        val app = item.optString("app", "Payment App")  
        val amount = item.optString("amount")  
        val date = item.optString("date")  
        val reference = item.optString("reference")  

        val incoming = type == "INCOMING"  

        val transactionCard = card()  
        val row = horizontalRow()  

        val icon = label(  
            if (incoming) "↓" else "↑",  
            25f,  
            if (incoming) green else red,  
            true  
        )  

        row.addView(icon)  

        val details = LinearLayout(this).apply {  
            orientation = LinearLayout.VERTICAL  
            setPadding(dp(12), 0, dp(5), 0)  
        }  

        details.addView(  
            label(app, 14f, darkText, true)  
        )  

        details.addView(  
            label(  
                if (incoming) tr("money_received")  
                else tr("money_sent"),  
                12f,  
                mutedText  
            )  
        )  

        details.addView(  
            label(date, 11f, mutedText)  
        )  

        if (reference.isNotBlank()) {  
            details.addView(  
                label(  
                    "Ref: $reference",  
                    10f,  
                    mutedText  
                )  
            )  
        }  
// Payment Confirmation Status

val isBankConfirmed = item.optBoolean(
    "bank_confirmed",
    false
)

val paymentStatus = TextView(this).apply {

    text = if (isBankConfirmed) {
        "🟢 Bank Confirmed"
    } else {
        "🟡 UPI Notification Received"
    }

    textSize = 12f

    setTextColor(
        android.graphics.Color.parseColor(
            if (isBankConfirmed) "#16A34A" else "#D97706"
        )
    )

    setTypeface(null, android.graphics.Typeface.BOLD)

    setPadding(0, 6, 0, 4)
}

details.addView(paymentStatus)
        row.addView(  
            details,  
            LinearLayout.LayoutParams(  
                0,  
                ViewGroup.LayoutParams.WRAP_CONTENT,  
                1f  
            )  
        )  

        row.addView(  
            label(  
                (if (incoming) "+" else "-") + "₹" + amount,  
                15f,  
                if (incoming) green else red,  
                true  
            )  
        )  

        transactionCard.addView(row)  
        historyLayout.addView(transactionCard)  
    }  
}  

private fun createSettingsScreen() {  

showingSettings = true  

val root = LinearLayout(this).apply {  
    orientation = LinearLayout.VERTICAL  
    setPadding(dp(18), dp(18), dp(18), dp(20))  
    setBackgroundColor(pageBackground)  
}  

val scrollView = ScrollView(this)  

val content = LinearLayout(this).apply {  
    orientation = LinearLayout.VERTICAL  
    setPadding(0, 0, 0, dp(15))  
}  

// APP HEADER  
content.addView(  
    label("PAYALERT AI", 25f, navy, true)  
)  

content.addView(  
    sectionTitle(tr("settings"))  
)  

// SMART PAYMENT ALERT SETTINGS
content.addView(
sectionTitle("Smart Payment Alerts")
)

val soundCard = card()

// INCOMING PAYMENT SOUND
val incomingSwitch = Switch(this).apply {

text = tr("incoming_sound")

isChecked = prefs.getBoolean(
    "incoming_sound_enabled",
    true
)

setOnCheckedChangeListener { _, checked ->
    prefs.edit()
        .putBoolean(
            "incoming_sound_enabled",
            checked
        )
        .apply()
}

}

soundCard.addView(incomingSwitch)

// OUTGOING PAYMENT SOUND
val outgoingSwitch = Switch(this).apply {

text = tr("outgoing_sound")

isChecked = prefs.getBoolean(
    "outgoing_sound_enabled",
    true
)

setOnCheckedChangeListener { _, checked ->
    prefs.edit()
        .putBoolean(
            "outgoing_sound_enabled",
            checked
        )
        .apply()
}

}

soundCard.addView(outgoingSwitch)

content.addView(soundCard)

// LANGUAGE SETTINGS  
content.addView(  
    sectionTitle(tr("language"))  
)  

val languageCard = card()  

languageCard.addView(  
    label(  
        "Select Your Preferred Language",  
        15f,  
        darkText,  
        true  
    )  
)  

val languageSpinner = Spinner(this)  

languageSpinner.adapter = ArrayAdapter(  
    this,  
    android.R.layout.simple_spinner_dropdown_item,  
    languageNames  
)  

val savedLanguage =  
    prefs.getString("app_language", "en") ?: "en"  

val selectedIndex =  
    languageCodes.indexOf(savedLanguage).coerceAtLeast(0)  

languageSpinner.setSelection(selectedIndex)  

languageCard.addView(languageSpinner)  

// APPLY LANGUAGE BUTTON  
val applyButton = actionButton(  
    tr("apply_language"),  
    blue  
)  

applyButton.setOnClickListener {  

    val selectedPosition =  
        languageSpinner.selectedItemPosition  

    if (selectedPosition in languageCodes.indices) {  

        val selectedCode =  
            languageCodes[selectedPosition]  

        prefs.edit()  
            .putString("app_language", selectedCode)  
            .apply()  

        Toast.makeText(  
            this,  
            "Language updated successfully",  
            Toast.LENGTH_SHORT  
        ).show()  

        createDashboard()  
    }  
}  

languageCard.addView(applyButton)  

content.addView(languageCard)  

// BACK TO DASHBOARD  
val backButton = actionButton(  
    tr("back_dashboard"),  
    navy  
)  

backButton.setOnClickListener {  
    createDashboard()  
}  

content.addView(  
    backButton,  
    LinearLayout.LayoutParams(  
        ViewGroup.LayoutParams.MATCH_PARENT,  
        dp(48)  
    ).apply {  
        setMargins(  
            0,  
            dp(20),  
            0,  
            0  
        )  
    }  
)  

scrollView.addView(content)  

root.addView(  
    scrollView,  
    LinearLayout.LayoutParams(  
        ViewGroup.LayoutParams.MATCH_PARENT,  
        0,  
        1f  
    )  
)  

setContentView(root)

}

private fun createReportsScreen() {  

    showingSettings = true  

    val root = LinearLayout(this).apply {  
        orientation = LinearLayout.VERTICAL  
        setBackgroundColor(pageBackground)  
    }  

    val scroll = ScrollView(this)  

    val content = LinearLayout(this).apply {  
        orientation = LinearLayout.VERTICAL  
        setPadding(dp(17), dp(18), dp(17), dp(25))  
    }  

    content.addView(  
        label("PAYALERT AI", 24f, navy, true)  
    )  

    content.addView(sectionTitle(tr("reports")))  

    val payments = try {  
        JSONArray(  
            prefs.getString("payments", "[]") ?: "[]"  
        )  
    } catch (_: Exception) {  
        JSONArray()  
    }  

    val formatter = SimpleDateFormat(  
        "dd-MM-yyyy hh:mm a",  
        Locale.getDefault()  
    )  

    val now = Calendar.getInstance()  

    val todayStart = Calendar.getInstance().apply {  
        set(Calendar.HOUR_OF_DAY, 0)  
        set(Calendar.MINUTE, 0)  
        set(Calendar.SECOND, 0)  
        set(Calendar.MILLISECOND, 0)  
    }  

    val weekStart = Calendar.getInstance().apply {  
        set(Calendar.DAY_OF_WEEK, firstDayOfWeek)  
        set(Calendar.HOUR_OF_DAY, 0)  
        set(Calendar.MINUTE, 0)  
        set(Calendar.SECOND, 0)  
        set(Calendar.MILLISECOND, 0)  
    }  

    if (weekStart.after(now)) {  
        weekStart.add(Calendar.DAY_OF_MONTH, -7)  
    }  

    val monthStart = Calendar.getInstance().apply {  
        set(Calendar.DAY_OF_MONTH, 1)  
        set(Calendar.HOUR_OF_DAY, 0)  
        set(Calendar.MINUTE, 0)  
        set(Calendar.SECOND, 0)  
        set(Calendar.MILLISECOND, 0)  
    }  

    var dailyIn = 0.0  
    var dailyOut = 0.0  
    var weeklyIn = 0.0  
    var weeklyOut = 0.0  
    var monthlyIn = 0.0  
    var monthlyOut = 0.0  

    var dailyCount = 0  
    var weeklyCount = 0  
    var monthlyCount = 0  

    for (i in 0 until payments.length()) {  

        val item = payments.optJSONObject(i) ?: continue  

        val amount = item.optString("amount")  
            .replace(",", "")  
            .replace("₹", "")  
            .toDoubleOrNull() ?: 0.0  

        val type = item.optString("type")  

        val date = try {  
            formatter.parse(item.optString("date"))  
        } catch (_: Exception) {  
            null  
        } ?: continue  

        val time = date.time  

        val incoming = type == "INCOMING"  

        if (time >= todayStart.timeInMillis) {  
            dailyCount++  

            if (incoming) dailyIn += amount  
            else dailyOut += amount  
        }  

        if (time >= weekStart.timeInMillis) {  
            weeklyCount++  

            if (incoming) weeklyIn += amount  
            else weeklyOut += amount  
        }  

        if (time >= monthStart.timeInMillis) {  
            monthlyCount++  

            if (incoming) monthlyIn += amount  
            else monthlyOut += amount  
        }  
    }  

    content.addView(sectionTitle(tr("daily_report")))

addReportCard(content, tr("today_received"), dailyIn, green)
addReportCard(content, tr("today_sent"), dailyOut, red)

content.addView(
reportCountCard(tr("today_transactions"), dailyCount)
)

content.addView(sectionTitle(tr("weekly_report")))

addReportCard(content, tr("weekly_received"), weeklyIn, green)
addReportCard(content, tr("weekly_sent"), weeklyOut, red)

content.addView(
reportCountCard(tr("weekly_transactions"), weeklyCount)
)

content.addView(sectionTitle(tr("monthly_report")))

addReportCard(content, tr("monthly_received"), monthlyIn, green)
addReportCard(content, tr("monthly_sent"), monthlyOut, red)

content.addView(
reportCountCard(tr("monthly_transactions"), monthlyCount)
)

val backButton = actionButton(  
        "← BACK TO DASHBOARD",  
        navy  
    )  

    backButton.setOnClickListener {  
        createDashboard()  
    }  

    content.addView(  
        backButton,  
        LinearLayout.LayoutParams(  
            ViewGroup.LayoutParams.MATCH_PARENT,  
            dp(48)  
        ).apply {  
            setMargins(0, dp(20), 0, 0)  
        }  
    )  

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

private fun addReportCard(  
    parent: LinearLayout,  
    title: String,  
    amount: Double,  
    color: Int  
) {  

    val reportCard = card()  

    reportCard.addView(  
        label(title, 13f, mutedText, true)  
    )  

    reportCard.addView(  
        label(currency(amount), 21f, color, true)  
    )  

    parent.addView(reportCard)  
}  

private fun reportCountCard(  
    title: String,  
    count: Int  
): LinearLayout {  

    val reportCard = card()  

    val row = horizontalRow()  

    row.addView(  
        label(title, 13f, mutedText, true),  
        LinearLayout.LayoutParams(  
            0,  
            ViewGroup.LayoutParams.WRAP_CONTENT,  
            1f  
        )  
    )  

    row.addView(  
        label(count.toString(), 22f, blue, true)  
    )  

    reportCard.addView(row)  

    return reportCard  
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
private fun setUpdateButtonState(
    button: TextView,
    label: String,
    color: Int,
    enabled: Boolean = true
) {
    button.apply {
        text = label
        isEnabled = enabled
        background = rounded(color, 12)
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

    return (  
        value * resources.displayMetrics.density  
    ).toInt()  
}  

@Deprecated("Deprecated in Android")  
override fun onBackPressed() {  

    if (showingSettings) {  
        createDashboard()  
    } else {  
        super.onBackPressed()  
    }  
}
private fun showPaymentForm(
    planId: String,
    planName: String,
    amount: Double,
    billingPeriod: String
) {

    if (authAccessToken.isNullOrBlank()) {
        android.widget.Toast.makeText(
            this,
            "Please login again",
            android.widget.Toast.LENGTH_LONG
        ).show()
        return
    }

    val layout = android.widget.LinearLayout(this)
    layout.orientation = android.widget.LinearLayout.VERTICAL
    layout.setPadding(dp(20), dp(15), dp(20), dp(10))

    val details = android.widget.TextView(this)
    details.text =
        "$planName\n" +
        "${billingPeriod.uppercase()} PLAN\n" +
        "Amount: ₹${amount.toLong()}"

    details.textSize = 18f
    details.setTextColor(android.graphics.Color.BLACK)

    layout.addView(details)

    val qrImage = android.widget.ImageView(this)

    qrImage.layoutParams =
        android.widget.LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            dp(230)
        )

    qrImage.scaleType =
        android.widget.ImageView.ScaleType.FIT_CENTER

    layout.addView(qrImage)

    val upiText = android.widget.TextView(this)
    upiText.text = "Loading UPI payment details..."
    upiText.textSize = 15f

    layout.addView(upiText)

    val utrInput = android.widget.EditText(this)
    utrInput.hint = "Enter UTR / Transaction ID"
    utrInput.inputType = 2

    layout.addView(utrInput)

    val dialog = android.app.AlertDialog.Builder(this)
        .setTitle("PayAlert AI - UPI Payment")
        .setView(layout)
        .setNegativeButton("CANCEL", null)
        .setPositiveButton("SUBMIT PAYMENT", null)
        .create()

    dialog.setOnShowListener {

        dialog.getButton(
            android.app.AlertDialog.BUTTON_POSITIVE
        ).setOnClickListener {

            val utr = utrInput.text.toString().trim()

            if (utr.length < 6) {
                utrInput.error = "Enter valid UTR number"
                return@setOnClickListener
            }

            dialog.getButton(
                android.app.AlertDialog.BUTTON_POSITIVE
            ).isEnabled = false

            submitPaymentRequest(
                planId,
                billingPeriod,
                utr,
                dialog
            )
        }
    }

    dialog.show()

    Thread {

        var qrUrl = ""
        var upiId = ""
        var payeeName = ""

        try {

            val url = java.net.URL(
                "$supabaseUrl/rest/v1/payalert_payment_settings?id=eq.1&select=upi_id,payee_name,qr_image_url"
            )

            val connection =
                url.openConnection() as java.net.HttpURLConnection

            connection.requestMethod = "GET"

            connection.setRequestProperty(
                "apikey",
                supabaseAnonKey
            )

            connection.setRequestProperty(
                "Authorization",
                "Bearer $authAccessToken"
            )

            if (connection.responseCode in 200..299) {

                val response = connection.inputStream
                    .bufferedReader()
                    .use { it.readText() }

                val array = org.json.JSONArray(response)

                if (array.length() > 0) {

                    val settings = array.getJSONObject(0)

                    qrUrl = settings.optString("qr_image_url")
                    upiId = settings.optString("upi_id")
                    payeeName = settings.optString("payee_name")
                }
            }

            connection.disconnect()

        } catch (e: Exception) {
            android.util.Log.e("PayAlertAI", "QR loading error", e)
        }

        var bitmap: android.graphics.Bitmap? = null

        try {

            if (qrUrl.startsWith("https://")) {

                val imageUrl = java.net.URL(qrUrl)

                bitmap = imageUrl.openConnection()
                    .getInputStream()
                    .use {
                        android.graphics.BitmapFactory.decodeStream(it)
                    }
            }

        } catch (e: Exception) {
            android.util.Log.e("PayAlertAI", "QR image error", e)
        }

        runOnUiThread {

            if (bitmap != null) {
                qrImage.setImageBitmap(bitmap)
            }

            upiText.text =
                "Payee: $payeeName\nUPI ID: $upiId"
        }

    }.start()
}


private fun submitPaymentRequest(
planId: String,
billingPeriod: String,
utr: String,
dialog: android.app.AlertDialog
) {

Thread {

    var success = false
    var errorMessage = ""

    try {

        val url = java.net.URL(
            "$supabaseUrl/rest/v1/rpc/submit_payalert_payment_request"
        )

        val connection =
            url.openConnection() as java.net.HttpURLConnection

        connection.requestMethod = "POST"
        connection.doOutput = true

        connection.setRequestProperty("apikey", supabaseAnonKey)
        connection.setRequestProperty(
            "Authorization",
            "Bearer ${authAccessToken.orEmpty()}"
        )
        connection.setRequestProperty(
            "Content-Type",
            "application/json"
        )

        val body = org.json.JSONObject().apply {
            put("p_plan_id", planId)
            put("p_billing_period", billingPeriod)
            put("p_utr", utr.trim())
        }

        connection.outputStream.use {
            it.write(body.toString().toByteArray(Charsets.UTF_8))
        }

        val responseCode = connection.responseCode

        val responseStream =
            if (responseCode in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }

        val responseText = responseStream?.bufferedReader()
            ?.use { it.readText() } ?: ""

        success = responseCode in 200..299

        errorMessage = if (
            responseText.contains("unique_payment_utr", true) ||
            responseText.contains("23505", true)
        ) {
            "This UTR number has already been submitted.\n\n" +
            "Please enter a different valid UTR number."
        } else {
            "Unable to submit your payment request.\n\n" +
            "Please check your details and try again."
        }

        connection.disconnect()

    } catch (e: Exception) {

        errorMessage =
            "Network error. Please check your internet connection and try again."

    }

    runOnUiThread {

        if (success) {

            dialog.dismiss()

            android.app.AlertDialog.Builder(this)
                .setTitle("Payment Request Submitted")
                .setMessage(
                    "Your payment request has been submitted.\n\n" +
                    "Admin verification is pending."
                )
                .setPositiveButton("OK", null)
                .show()

        } else {

            dialog.getButton(
                android.app.AlertDialog.BUTTON_POSITIVE
            )?.isEnabled = true

            android.app.AlertDialog.Builder(this)
                .setTitle("Payment Submission Failed")
                .setMessage(errorMessage)
                .setPositiveButton("OK", null)
                .show()
        }
    }

}.start()

}

private fun createAdminPanel() {

    val container = LinearLayout(this)
    container.orientation = LinearLayout.VERTICAL
    container.setPadding(dp(16), dp(14), dp(16), dp(14))

    container.setBackgroundColor(Color.WHITE)

    val scrollView = ScrollView(this)
    scrollView.addView(container)

    val dialog = AlertDialog.Builder(this)
        .setTitle("PAYALERT AI - ADMIN CONTROL CENTER")
        .setView(scrollView)
        .setNegativeButton("CLOSE", null)
        .create()


    // ADMIN DASHBOARD HEADER

    val header = TextView(this).apply {
        text = "⚙ FREE TRIAL MANAGEMENT"
        textSize = 18f
        setTypeface(null, Typeface.BOLD)
        setTextColor(Color.rgb(30, 41, 59))
        setPadding(0, dp(12), 0, dp(12))
    }

    container.addView(header)

    // TRIAL STATUS CARD

    val statusText = TextView(this).apply {
        text = "Loading Trial Settings..."
        textSize = 14f
        setTextColor(Color.rgb(22, 163, 74))
        setPadding(dp(12), dp(12), dp(12), dp(12))
        background = rounded(Color.rgb(240, 253, 244), 12)
    }

    container.addView(statusText)

    // FREE TRIAL SWITCH

    val trialSwitch = Switch(this).apply {
        text = "Enable Free Trial"
        textSize = 15f
        setTextColor(Color.DKGRAY)
        setPadding(0, dp(16), 0, dp(12))
    }

    container.addView(trialSwitch)

    // TRIAL DAYS LABEL

    val daysLabel = TextView(this).apply {
        text = "Trial Duration (Days)"
        textSize = 14f
        setTypeface(null, Typeface.BOLD)
        setTextColor(Color.DKGRAY)
        setPadding(0, dp(12), 0, dp(8))
    }

    container.addView(daysLabel)

    // TRIAL DAYS OPTIONS

    val daysSpinner = Spinner(this)

    val dayOptions = arrayOf(
        "7 Days",
        "14 Days",
        "30 Days",
        "Custom Days"
    )

    daysSpinner.adapter = android.widget.ArrayAdapter(
        this,
        android.R.layout.simple_spinner_dropdown_item,
        dayOptions
    )

    container.addView(daysSpinner)

    // CUSTOM DAYS INPUT

    val customDays = EditText(this).apply {
    hint = "Enter custom trial days (1-365)"
    inputType = android.text.InputType.TYPE_CLASS_NUMBER
    isFocusable = true
    isFocusableInTouchMode = true
    isClickable = true
    isEnabled = true
    showSoftInputOnFocus = true
    textSize = 16f
    setSingleLine(true)
    setPadding(dp(12), dp(10), dp(12), dp(10))

    setOnClickListener {
        requestFocus()

        val imm = getSystemService(
            android.content.Context.INPUT_METHOD_SERVICE
        ) as android.view.inputmethod.InputMethodManager

        imm.showSoftInput(
            this,
            android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT
        )
    }
}

    container.addView(customDays)

    daysSpinner.onItemSelectedListener =
    object : android.widget.AdapterView.OnItemSelectedListener {

        override fun onItemSelected(
            parent: android.widget.AdapterView<*>,
            view: android.view.View?,
            position: Int,
            id: Long
        ) {
            customDays.visibility =
                if (position == 3) android.view.View.VISIBLE
                else android.view.View.GONE
        }

        override fun onNothingSelected(
            parent: android.widget.AdapterView<*>
        ) {}
    }

    // SAVE BUTTON

    val saveButton = actionButton(
        "SAVE TRIAL SETTINGS",
        Color.rgb(22, 163, 74)
    )

    container.addView(
        saveButton,
        LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            dp(48)
        ).apply {
            setMargins(0, dp(18), 0, dp(16))
        }
    )

    // LOAD CURRENT SETTINGS

    loadFreeTrialSettings(
        trialSwitch,
        daysSpinner,
        customDays,
        statusText
    )

    // SAVE SETTINGS

    saveButton.setOnClickListener {

        val selectedDays = when (daysSpinner.selectedItemPosition) {
            0 -> 7
            1 -> 14
            2 -> 30
            else -> customDays.text.toString().toIntOrNull() ?: 0
        }

        if (selectedDays !in 1..365) {
            customDays.error = "Enter days between 1 and 365"
            return@setOnClickListener
        }

        saveButton.isEnabled = false

        saveFreeTrialSettings(
            trialSwitch.isChecked,
            selectedDays,
            statusText,
            saveButton
        )
    }

// =====================================
// PLAN MANAGEMENT
// =====================================

val planHeader = TextView(this).apply {
    text = "💎 PLAN MANAGEMENT"
    textSize = 18f
    setTypeface(null, Typeface.BOLD)
    setTextColor(Color.rgb(30, 41, 59))
    setPadding(0, dp(24), 0, dp(12))
}

container.addView(planHeader)

val planStatus = TextView(this).apply {
    text = "Loading subscription plans..."
    textSize = 13f
    setTextColor(Color.rgb(37, 99, 235))
    setPadding(dp(12), dp(10), dp(12), dp(10))
    background = rounded(Color.rgb(239, 246, 255), 12)
}

container.addView(planStatus)

val planContainer = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
}

container.addView(planContainer)

fun loadAdminPlans() {

    planContainer.removeAllViews()
    planStatus.text = "Loading subscription plans..."

    Thread {

        var plans: JSONArray? = null
        var error: String? = null

        try {

           val url = java.net.URL(
    "$supabaseUrl/rest/v1/rpc/admin_get_payalert_plans"
)

val connection =
    url.openConnection() as java.net.HttpURLConnection

connection.requestMethod = "POST"
connection.doOutput = true
connection.connectTimeout = 15000
connection.readTimeout = 15000

connection.setRequestProperty("apikey", supabaseAnonKey)
connection.setRequestProperty(
    "Authorization",
    "Bearer ${authAccessToken.orEmpty()}"
)
connection.setRequestProperty(
    "Content-Type",
    "application/json"
)

connection.outputStream.use {
    it.write("{}".toByteArray())
} 

            val code = connection.responseCode

            val response = if (code in 200..299) {
                connection.inputStream.bufferedReader().use {
                    it.readText()
                }
            } else {
                connection.errorStream?.bufferedReader()?.use {
                    it.readText()
                } ?: ""
            }

            if (code in 200..299) {
                plans = JSONArray(response)
            } else {
                error = "HTTP $code: $response"
            }

            connection.disconnect()

        } catch (e: Exception) {
            error = e.message ?: "Unable to load plans"
        }

        runOnUiThread {

            planContainer.removeAllViews()

            if (plans == null) {
                planStatus.text = "Error: ${error ?: "Unknown error"}"
                planStatus.setTextColor(Color.RED)
                return@runOnUiThread
            }

            if (plans!!.length() == 0) {
                planStatus.text = "No subscription plans found."
                return@runOnUiThread
            }

            planStatus.text =
                "Edit plan details and save your changes."

            for (i in 0 until plans!!.length()) {

                val plan = plans!!.optJSONObject(i) ?: continue

                val planId = plan.optString("id")

                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(14), dp(14), dp(14), dp(14))
                    background = rounded(
                        Color.rgb(248, 250, 252),
                        14
                    )
                }

                val params = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )

                params.setMargins(0, dp(8), 0, dp(10))

                planContainer.addView(card, params)

                val title = TextView(this).apply {
                    text = plan.optString("plan_name")
                    textSize = 17f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.rgb(30, 41, 59))
                }

                card.addView(title)

                fun inputField(
                    hintText: String,
                    value: String,
                    numeric: Boolean = false
                ): EditText {

                    return EditText(this).apply {
                        hint = hintText
                        setText(value)
                        textSize = 14f
                        setSingleLine(true)
                        setPadding(
                            dp(12), dp(9),
                            dp(12), dp(9)
                        )

                        if (numeric) {
                            inputType =
                                android.text.InputType.TYPE_CLASS_NUMBER or
                                android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
                        }
                    }
                }

                val nameInput = inputField(
                    "Plan Name",
                    plan.optString("plan_name")
                )

                card.addView(nameInput)

                val monthlyInput = inputField(
                    "Monthly Price",
                    plan.optString("monthly_price"),
                    true
                )

                card.addView(monthlyInput)

                val yearlyInput = inputField(
                    "Yearly Price",
                    plan.optString("yearly_price"),
                    true
                )

                card.addView(yearlyInput)

                // YEARLY OFFER SWITCH
val offerSwitch = Switch(this@MainActivity).apply {
    text = "Enable Yearly Offer"
    isChecked = plan.optBoolean("yearly_offer_enabled", true)
    textSize = 14f
    setTextColor(Color.BLACK)
}

card.addView(offerSwitch)

// OFFER TEXT
val offerTextInput = EditText(this@MainActivity).apply {
    hint = "Yearly Offer Text"
    setText(plan.optString("offer_text", "SPECIAL YEARLY OFFER"))
    textSize = 14f
    setSingleLine(true)
    setPadding(dp(12), dp(9), dp(12), dp(9))
}

card.addView(offerTextInput)

// PLAN ACTIVE / INACTIVE
val activeSwitch = Switch(this@MainActivity).apply {
    text = "Plan Active"
    isChecked = plan.optBoolean("is_active", true)
    textSize = 14f
    setTextColor(Color.BLACK)
}

card.addView(activeSwitch)

// SAVE PLAN BUTTON
val savePlanButton = Button(this@MainActivity).apply {
    text = "SAVE PLAN CHANGES"
    isAllCaps = false
    setTextColor(Color.WHITE)
    setBackgroundTintList(
        android.content.res.ColorStateList.valueOf(
            Color.rgb(22, 163, 74)
        )
    )
}

card.addView(
    savePlanButton,
    LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        dp(48)
    ).apply {
        setMargins(0, dp(12), 0, dp(10))
    }
)

savePlanButton.setOnClickListener {

    val planName = nameInput.text.toString().trim()
    val monthlyPrice = monthlyInput.text.toString().toDoubleOrNull()
    val yearlyPrice = yearlyInput.text.toString().toDoubleOrNull()
    val offerText = offerTextInput.text.toString().trim()

    if (planName.length < 2) {
        nameInput.error = "Enter valid plan name"
        return@setOnClickListener
    }

    if (monthlyPrice == null || monthlyPrice < 0) {
        monthlyInput.error = "Enter valid monthly price"
        return@setOnClickListener
    }

    if (yearlyPrice == null || yearlyPrice < 0) {
        yearlyInput.error = "Enter valid yearly price"
        return@setOnClickListener
    }

    if (offerSwitch.isChecked && offerText.isBlank()) {
        offerTextInput.error = "Enter yearly offer text"
        return@setOnClickListener
    }

    savePlanButton.isEnabled = false
    savePlanButton.text = "SAVING..."

    Thread {

        var success = false
        var errorMessage = ""

        try {

            val url = java.net.URL(
                "$supabaseUrl/rest/v1/rpc/admin_update_payalert_plan"
            )

            val connection =
                url.openConnection() as java.net.HttpURLConnection

            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.connectTimeout = 15000
            connection.readTimeout = 15000

            connection.setRequestProperty("apikey", supabaseAnonKey)
            connection.setRequestProperty(
                "Authorization",
                "Bearer ${authAccessToken.orEmpty()}"
            )
            connection.setRequestProperty(
                "Content-Type",
                "application/json"
            )

            val payload = JSONObject().apply {
                put("p_plan_id", planId)
                put("p_plan_name", planName)
                put("p_monthly_price", monthlyPrice)
                put("p_yearly_price", yearlyPrice)
                put("p_yearly_offer_enabled", offerSwitch.isChecked)
                put("p_offer_text", offerText)
                put("p_is_active", activeSwitch.isChecked)
            }

            connection.outputStream.use {
                it.write(payload.toString().toByteArray())
            }

            val code = connection.responseCode

            val response = if (code in 200..299) {
                connection.inputStream.bufferedReader().use {
                    it.readText()
                }
            } else {
                connection.errorStream?.bufferedReader()?.use {
                    it.readText()
                } ?: "Unknown server error"
            }

            success = code in 200..299

            if (!success) {
                errorMessage = "HTTP $code: $response"
            }

            connection.disconnect()

        } catch (e: Exception) {
            errorMessage = e.message ?: "Unable to save plan"
        }

        runOnUiThread {

            savePlanButton.isEnabled = true
            savePlanButton.text = "SAVE PLAN CHANGES"

            if (success) {

                Toast.makeText(
                    this@MainActivity,
                    "Plan updated successfully!",
                    Toast.LENGTH_LONG
                ).show()

                loadAdminPlans()

            } else {

                Toast.makeText(
                    this@MainActivity,
                    "Plan Save Failed: $errorMessage",
                    Toast.LENGTH_LONG
                ).show()
            }
        }

    }.start()
}

            } // END PLAN FOR LOOP

        } // END runOnUiThread

    }.start() // END THREAD

} // END loadAdminPlans FUNCTION

loadAdminPlans()
                
// ==================================
// SUBSCRIBER STATISTICS DASHBOARD
// ==================================

val statsHeader = TextView(this).apply {
    text = "📊 SUBSCRIBER STATISTICS"
    textSize = 19f
    setTypeface(null, Typeface.BOLD)
    setTextColor(Color.rgb(30, 41, 59))
    setPadding(0, dp(22), 0, dp(12))
}

container.addView(statsHeader)

val statsStatus = TextView(this).apply {
    text = "Loading subscriber statistics..."
    textSize = 13f
    setTextColor(Color.DKGRAY)
    setPadding(0, dp(5), 0, dp(10))
}

container.addView(statsStatus)

val statsContainer = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
}

container.addView(statsContainer)

val refreshStatsButton = Button(this).apply {
    text = "↻ REFRESH STATISTICS"
    isAllCaps = false
}

container.addView(refreshStatsButton)

fun loadSubscriberStats() {

    statsStatus.text = "Loading statistics..."
    statsContainer.removeAllViews()
    refreshStatsButton.isEnabled = false

    Thread {

        var stats: JSONObject? = null
        var error: String? = null
        var connection: java.net.HttpURLConnection? = null

        try {

            val url = java.net.URL(
                "$supabaseUrl/rest/v1/rpc/admin_get_payalert_subscriber_stats"
            )

            connection =
                url.openConnection() as java.net.HttpURLConnection

            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.connectTimeout = 15000
            connection.readTimeout = 15000

            connection.setRequestProperty(
                "apikey", supabaseAnonKey
            )

            connection.setRequestProperty(
                "Authorization",
                "Bearer ${authAccessToken.orEmpty()}"
            )

            connection.setRequestProperty(
                "Content-Type", "application/json"
            )

            connection.outputStream.use {
                it.write("{}".toByteArray())
            }

            val code = connection.responseCode

            val response = if (code in 200..299) {
                connection.inputStream.bufferedReader().use {
                    it.readText()
                }
            } else {
                connection.errorStream?.bufferedReader()?.use {
                    it.readText()
                } ?: ""
            }

            if (code in 200..299) {
                stats = JSONObject(response)
            } else {
                error = "HTTP $code: $response"
            }

        } catch (e: Exception) {
            error = e.message ?: "Statistics loading failed"
        } finally {
            connection?.disconnect()
        }

        runOnUiThread {

            refreshStatsButton.isEnabled = true

            if (stats == null) {
                statsStatus.text =
                    "Unable to load statistics: ${error ?: "Unknown error"}"
                return@runOnUiThread
            }

            statsContainer.removeAllViews()

            val items = listOf(
                "Total Subscribers" to "total_subscribers",
                "Active Subscribers" to "active_subscribers",
                "Expired Subscribers" to "expired_subscribers",
                "Active Free Trial Users" to "trial_users",
                "Basic Plan" to "basic_subscribers",
                "Standard Plan" to "standard_subscribers",
                "Premium Plan" to "premium_subscribers",
                "Monthly Subscriptions" to "monthly_subscribers",
                "Yearly Subscriptions" to "yearly_subscribers"
            )

            for ((title, key) in items) {

                val value = stats!!.optInt(key, 0)

                val card = TextView(this).apply {
                    text = "$title\n$value"
                    textSize = 16f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.rgb(30, 41, 59))
                    setPadding(
                        dp(16), dp(13), dp(16), dp(13)
                    )
                    background = android.graphics.drawable.GradientDrawable().apply {
                        setColor(Color.rgb(241, 245, 249))
                        cornerRadius = dp(12).toFloat()
                        setStroke(dp(1), Color.rgb(226, 232, 240))
                    }
                }

                val params = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )

                params.setMargins(0, dp(5), 0, dp(5))

                statsContainer.addView(card, params)
            }

            statsStatus.text =
                "Statistics loaded successfully ✓"
        }

    }.start()
}

refreshStatsButton.setOnClickListener {
    loadSubscriberStats()
}

loadSubscriberStats()

// ==================================
// END SUBSCRIBER STATISTICS
// ==================================

// ==========================================
// CUSTOMER SUBSCRIPTION MANAGEMENT
// ==========================================

val customerHeader = TextView(this).apply {
    text = "👥 CUSTOMER SUBSCRIPTION MANAGEMENT"
    textSize = 19f
    setTypeface(null, Typeface.BOLD)
    setTextColor(Color.rgb(30, 41, 59))
    setPadding(0, dp(24), 0, dp(12))
}

container.addView(customerHeader)

val customerSearch = EditText(this).apply {
    hint = "Search username or email..."
    textSize = 14f
    setSingleLine(true)
}

container.addView(customerSearch)

val customerFilter = Spinner(this)

val filterOptions = listOf(
    "All Customers",
    "Active",
    "Trial",
    "Expired",
    "Trial Expired",
    "Not Subscribed"
)

customerFilter.adapter = android.widget.ArrayAdapter(
    this,
    android.R.layout.simple_spinner_dropdown_item,
    filterOptions
)

container.addView(customerFilter)

val customerStatus = TextView(this).apply {
    text = "Loading customers..."
    textSize = 13f
    setTextColor(Color.DKGRAY)
    setPadding(0, dp(10), 0, dp(8))
}

container.addView(customerStatus)

val customerContainer = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
}

container.addView(customerContainer)

val refreshCustomersButton = actionButton(
    "↻ REFRESH CUSTOMERS",
    navy
)

container.addView(refreshCustomersButton)

var customerData = JSONArray()
// CUSTOMER MANAGEMENT FUNCTION REFERENCES

var renderCustomers: () -> Unit = {}
var loadAdminCustomers: () -> Unit = {}
var manageCustomerSubscription: (String, String, Int) -> Unit = { _, _, _ -> }

renderCustomers = {

    customerContainer.removeAllViews()

    val searchText = customerSearch.text.toString()
        .trim().lowercase()

    val selectedFilter = filterOptions[
        customerFilter.selectedItemPosition
    ]

    var visibleCount = 0

    for (i in 0 until customerData.length()) {

        val customer = customerData.getJSONObject(i)

        val username = customer.optString("username")
        val email = customer.optString("email")
        val status = customer.optString("status")

        val searchContent =
            "$username $email".lowercase()

        if (searchText.isNotEmpty() &&
            !searchContent.contains(searchText)
        ) continue

        if (selectedFilter != "All Customers") {

            val expectedStatus = when (selectedFilter) {
                "Active" -> "active"
                "Trial" -> "trial"
                "Expired" -> "expired"
                "Trial Expired" -> "trial_expired"
                else -> "not_subscribed"
            }

            if (status != expectedStatus) continue
        }

        visibleCount++

        val userId = customer.optString("user_id")
        val planName = customer.optString(
            "plan_name",
            "No Paid Plan"
        )

        val billing = customer.optString(
            "billing_period",
            ""
        )

        val startDate = customer.optString(
            "subscription_started_at",
            ""
        )

        val expiryDate = customer.optString(
            "subscription_expires_at",
            ""
        )

        val trialExpiry = customer.optString(
            "trial_expires_at",
            ""
        )

        val hasPaidSubscription =
            !customer.isNull("subscription_started_at")

        val cardLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(14))

            background =
                android.graphics.drawable.GradientDrawable().apply {
                    setColor(Color.rgb(248, 250, 252))
                    cornerRadius = dp(14).toFloat()
                    setStroke(
                        dp(1),
                        Color.rgb(226, 232, 240)
                    )
                }
        }

        fun addCustomerText(
            textValue: String,
            size: Float,
            bold: Boolean = false
        ) {
            val textView = TextView(this).apply {
                text = textValue
                textSize = size
                setTextColor(Color.rgb(30, 41, 59))

                if (bold) {
                    setTypeface(null, Typeface.BOLD)
                }

                setPadding(0, dp(3), 0, dp(3))
            }

            cardLayout.addView(textView)
        }

        addCustomerText(
            username.ifBlank { "Customer" },
            17f,
            true
        )

        addCustomerText(email, 13f)

        addCustomerText(
            "Plan: $planName",
            14f,
            true
        )

        if (billing.isNotBlank()) {
            addCustomerText(
                "Billing: ${billing.uppercase()}",
                13f
            )
        }

        if (startDate.isNotBlank() &&
            startDate != "null"
        ) {
            addCustomerText(
                "Started: ${startDate.take(10)}",
                13f
            )
        }

        if (expiryDate.isNotBlank() &&
            expiryDate != "null"
        ) {
            addCustomerText(
                "Expires: ${expiryDate.take(10)}",
                13f
            )
        }

        if (trialExpiry.isNotBlank() &&
            trialExpiry != "null"
        ) {
            addCustomerText(
                "Trial Expiry: ${trialExpiry.take(10)}",
                13f
            )
        }

        addCustomerText(
            "Status: ${status.uppercase()}",
            14f,
            true
        )

        if (hasPaidSubscription) {

            val buttonRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, dp(10), 0, 0)
            }

            val extendButton = actionButton(
                "EXTEND",
                green
            )

            val cancelButton = actionButton(
                "CANCEL",
                Color.rgb(185, 28, 28)
            )

            buttonRow.addView(
                extendButton,
                LinearLayout.LayoutParams(
                    0,
                    dp(46),
                    1f
                ).apply {
                    setMargins(0, 0, dp(5), 0)
                }
            )

            buttonRow.addView(
                cancelButton,
                LinearLayout.LayoutParams(
                    0,
                    dp(46),
                    1f
                ).apply {
                    setMargins(dp(5), 0, 0, 0)
                }
            )

            cardLayout.addView(buttonRow)

            extendButton.setOnClickListener {

                val daysInput = EditText(this).apply {
                    hint = "Extension days (1-365)"
                    inputType = android.text.InputType.TYPE_CLASS_NUMBER
                    setText("30")
                }

                android.app.AlertDialog.Builder(this)
                    .setTitle("Extend Subscription")
                    .setMessage(
                        "Customer: $username\nEnter extension days:"
                    )
                    .setView(daysInput)
                    .setNegativeButton("CANCEL", null)
                    .setPositiveButton("CONFIRM", null)
                    .create()
                    .also { extendDialog ->

                        extendDialog.setOnShowListener {

                            extendDialog.getButton(
                                android.app.AlertDialog.BUTTON_POSITIVE
                            ).setOnClickListener {

                                val days = daysInput.text
                                    .toString()
                                    .toIntOrNull()

                                if (days == null ||
                                    days !in 1..365
                                ) {
                                    daysInput.error =
                                        "Enter 1 to 365 days"
                                    return@setOnClickListener
                                }

                                extendDialog.dismiss()

                                manageCustomerSubscription(
                                    userId,
                                    "extend",
                                    days
                                )
                            }
                        }

                        extendDialog.show()
                    }
            }

            cancelButton.setOnClickListener {

                android.app.AlertDialog.Builder(this)
                    .setTitle("Cancel Subscription?")
                    .setMessage(
                        "Are you sure you want to cancel " +
                        "$username's paid subscription?"
                    )
                    .setNegativeButton("NO", null)
                    .setPositiveButton("YES, CANCEL") { _, _ ->

                        manageCustomerSubscription(
                            userId,
                            "cancel",
                            30
                        )
                    }
                    .show()
            }
        }

        val cardParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )

        cardParams.setMargins(0, dp(7), 0, dp(7))

        customerContainer.addView(
            cardLayout,
            cardParams
        )
    }

    customerStatus.text =
        "Showing $visibleCount of ${customerData.length()} customers"
}

// SECURE EXTEND / CANCEL REQUEST

manageCustomerSubscription = { userId, action, days ->

    customerStatus.text = "Updating subscription..."
    refreshCustomersButton.isEnabled = false

    Thread {

        var success = false
        var message = ""

        var connection: java.net.HttpURLConnection? = null

        try {

            val url = java.net.URL(
                "$supabaseUrl/rest/v1/rpc/admin_manage_payalert_subscription"
            )

            connection =
                url.openConnection() as java.net.HttpURLConnection

            connection.requestMethod = "POST"
            connection.doOutput = true

            connection.connectTimeout = 15000
            connection.readTimeout = 15000

            connection.setRequestProperty(
                "apikey",
                supabaseAnonKey
            )

            connection.setRequestProperty(
                "Authorization",
                "Bearer ${authAccessToken.orEmpty()}"
            )

            connection.setRequestProperty(
                "Content-Type",
                "application/json"
            )

            val body = JSONObject().apply {
                put("p_user_id", userId)
                put("p_action", action)
                put("p_days", days)
            }

            connection.outputStream.use {
                it.write(
                    body.toString().toByteArray(Charsets.UTF_8)
                )
            }

            val code = connection.responseCode

            val response = if (code in 200..299) {
                connection.inputStream.bufferedReader().use {
                    it.readText()
                }
            } else {
                connection.errorStream?.bufferedReader()?.use {
                    it.readText()
                } ?: ""
            }

            success = code in 200..299

            message = if (success) {
                if (action == "extend") {
                    "Subscription extended successfully."
                } else {
                    "Subscription cancelled successfully."
                }
            } else {
                "Unable to update subscription: $response"
            }

        } catch (e: Exception) {
            message = e.message ?: "Network error"
        } finally {
            connection?.disconnect()
        }

        runOnUiThread {

            refreshCustomersButton.isEnabled = true

            android.app.AlertDialog.Builder(this)
                .setTitle(
                    if (success) "Success" else "Update Failed"
                )
                .setMessage(message)
                .setPositiveButton("OK", null)
                .show()

            if (success) {
                loadAdminCustomers()
            }
        }

    }.start()
}

// LOAD CUSTOMERS FROM SECURE RPC

loadAdminCustomers = {

    customerStatus.text = "Loading customers..."
    customerContainer.removeAllViews()
    refreshCustomersButton.isEnabled = false

    Thread {

        var result: JSONArray? = null
        var error: String? = null

        var connection: java.net.HttpURLConnection? = null

        try {

            val url = java.net.URL(
                "$supabaseUrl/rest/v1/rpc/admin_get_payalert_customers"
            )

            connection =
                url.openConnection() as java.net.HttpURLConnection

            connection.requestMethod = "POST"
            connection.doOutput = true

            connection.connectTimeout = 15000
            connection.readTimeout = 15000

            connection.setRequestProperty(
                "apikey",
                supabaseAnonKey
            )

            connection.setRequestProperty(
                "Authorization",
                "Bearer ${authAccessToken.orEmpty()}"
            )

            connection.setRequestProperty(
                "Content-Type",
                "application/json"
            )

            connection.outputStream.use {
                it.write("{}".toByteArray())
            }

            val code = connection.responseCode

            val response = if (code in 200..299) {
                connection.inputStream.bufferedReader().use {
                    it.readText()
                }
            } else {
                connection.errorStream?.bufferedReader()?.use {
                    it.readText()
                } ?: ""
            }

            if (code in 200..299) {
                result = JSONArray(response)
            } else {
                error = "HTTP $code: $response"
            }

        } catch (e: Exception) {
            error = e.message ?: "Customer loading failed"
        } finally {
            connection?.disconnect()
        }

        runOnUiThread {

            refreshCustomersButton.isEnabled = true

            if (result != null) {
                customerData = result!!
                renderCustomers()
            } else {
                customerStatus.text =
                    "Customer loading failed: ${error ?: "Unknown error"}"
            }
                }

    }.start()

} // END loadAdminCustomers LAMBDA

// SEARCH AND FILTER

customerSearch.addTextChangedListener(
    object : android.text.TextWatcher {

        override fun beforeTextChanged(
            s: CharSequence?,
            start: Int,
            count: Int,
            after: Int
        ) {}

        override fun onTextChanged(
            s: CharSequence?,
            start: Int,
            before: Int,
            count: Int
        ) {
            renderCustomers()
        }

        override fun afterTextChanged(
            s: android.text.Editable?
        ) {}
    }
)

customerFilter.onItemSelectedListener =
    object : android.widget.AdapterView.OnItemSelectedListener {

        override fun onItemSelected(
            parent: android.widget.AdapterView<*>?,
            view: View?,
            position: Int,
            id: Long
        ) {
            renderCustomers()
        }

        override fun onNothingSelected(
            parent: android.widget.AdapterView<*>?
        ) {}
    }

refreshCustomersButton.setOnClickListener {
    loadAdminCustomers()
}

loadAdminCustomers()

// ==========================================
// END CUSTOMER SUBSCRIPTION MANAGEMENT
// ==========================================
                    
    // EXISTING PENDING PAYMENTS

    val paymentHeader = TextView(this).apply {
        text = "💳 PAYMENT MANAGEMENT"
        textSize = 17f
        setTypeface(null, Typeface.BOLD)
        setTextColor(Color.rgb(30, 41, 59))
        setPadding(0, dp(20), 0, dp(12))
    }

    container.addView(paymentHeader)

// SEPARATE PAYMENT CONTAINER

val paymentContainer = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    setPadding(0, dp(8), 0, dp(12))
}

container.addView(paymentContainer)

// LOAD PENDING PAYMENTS

loadAdminPendingPayments(paymentContainer)

dialog.show()

dialog.window?.setSoftInputMode(
    android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
)

}

private fun loadFreeTrialSettings(
    trialSwitch: Switch,
    daysSpinner: Spinner,
    customDays: EditText,
    statusText: TextView
) {
    Thread {
        try {
            val url = java.net.URL(
                "$supabaseUrl/rest/v1/rpc/get_free_trial_settings"
            )

            val connection =
                url.openConnection() as java.net.HttpURLConnection

            connection.requestMethod = "POST"
            connection.doOutput = true

            connection.setRequestProperty("apikey", supabaseAnonKey)
            connection.setRequestProperty(
                "Authorization",
                "Bearer ${authAccessToken.orEmpty()}"
            )
            connection.setRequestProperty(
                "Content-Type",
                "application/json"
            )

            connection.outputStream.use {
                it.write("{}".toByteArray())
            }

            val responseCode = connection.responseCode

            val response = (
                if (responseCode in 200..299)
                    connection.inputStream
                else
                    connection.errorStream
                ).bufferedReader().use { it.readText() }

            connection.disconnect()

            if (responseCode !in 200..299) {
                throw Exception(response)
            }

            val data = JSONObject(response)

            val enabled = data.getBoolean("free_trial_enabled")
            val days = data.getInt("trial_days")

            runOnUiThread {
                trialSwitch.isChecked = enabled

                when (days) {
                    7 -> daysSpinner.setSelection(0)
                    14 -> daysSpinner.setSelection(1)
                    30 -> daysSpinner.setSelection(2)
                    else -> {
                        daysSpinner.setSelection(3)
                        customDays.setText(days.toString())
                    }
                }

                statusText.text =
                    "Free Trial: ${if (enabled) "ENABLED" else "DISABLED"} | $days Days"
            }

        } catch (e: Exception) {

            runOnUiThread {
                statusText.text = "Failed to load settings: ${e.message}"
            }

            android.util.Log.e(
                "PayAlertAI",
                "Trial settings load failed",
                e
            )
        }
    }.start()
}

private fun saveFreeTrialSettings(
    enabled: Boolean,
    days: Int,
    statusText: TextView,
    saveButton: TextView
) {
    Thread {
        try {
            val url = java.net.URL(
                "$supabaseUrl/rest/v1/rpc/update_free_trial_settings"
            )

            val connection =
                url.openConnection() as java.net.HttpURLConnection

            connection.requestMethod = "POST"
            connection.doOutput = true

            connection.setRequestProperty("apikey", supabaseAnonKey)
            connection.setRequestProperty(
                "Authorization",
                "Bearer ${authAccessToken.orEmpty()}"
            )
            connection.setRequestProperty(
                "Content-Type",
                "application/json"
            )

            val payload = JSONObject().apply {
                put("p_enabled", enabled)
                put("p_days", days)
            }

            connection.outputStream.use {
                it.write(payload.toString().toByteArray())
            }

            val responseCode = connection.responseCode

            val response = (
                if (responseCode in 200..299)
                    connection.inputStream
                else
                    connection.errorStream
                ).bufferedReader().use { it.readText() }

            connection.disconnect()

            if (responseCode !in 200..299) {
                throw Exception(response)
            }

            runOnUiThread {
                statusText.text =
                    "SUCCESS: Free Trial ${if (enabled) "ENABLED" else "DISABLED"} | $days Days"

                saveButton.isEnabled = true

                android.app.AlertDialog.Builder(this)
                    .setTitle("PayAlert AI")
                    .setMessage("Free Trial Settings Saved Successfully!")
                    .setPositiveButton("OK", null)
                    .show()
            }

        } catch (e: Exception) {

            runOnUiThread {
                saveButton.isEnabled = true

                statusText.text = "Save Failed: ${e.message}"

                android.app.AlertDialog.Builder(this)
                    .setTitle("Save Failed")
                    .setMessage(e.message ?: "Unknown error")
                    .setPositiveButton("OK", null)
                    .show()
            }

            android.util.Log.e(
                "PayAlertAI",
                "Trial settings save failed",
                e
            )
        }
    }.start()
}


private fun loadAdminPendingPayments(
    container: android.widget.LinearLayout
) {

    container.removeAllViews()

    val loading = android.widget.TextView(this)
    loading.text = "Loading pending payments..."
    loading.textSize = 17f

    container.addView(loading)

    Thread {

        var success = false
        var responseText = ""

        try {

            val url = java.net.URL(
                "$supabaseUrl/rest/v1/rpc/get_payalert_pending_payments"
            )

            val connection =
                url.openConnection() as java.net.HttpURLConnection

            connection.requestMethod = "POST"
            connection.doOutput = true

            connection.setRequestProperty(
                "apikey",
                supabaseAnonKey
            )

            connection.setRequestProperty(
                "Authorization",
                "Bearer ${authAccessToken.orEmpty()}"
            )

            connection.setRequestProperty(
                "Content-Type",
                "application/json"
            )

            connection.outputStream.use {
                it.write("{}".toByteArray())
            }

            val code = connection.responseCode

            val stream =
                if (code in 200..299) {
                    connection.inputStream
                } else {
                    connection.errorStream
                }

            responseText = stream?.bufferedReader()
                ?.use { it.readText() } ?: ""

            success = code in 200..299

            connection.disconnect()

        } catch (e: Exception) {

            responseText = e.message ?: "Network error"
        }

        runOnUiThread {

            container.removeAllViews()

            if (!success) {

                val error = android.widget.TextView(this)

                error.text = "Unable to load payments:\n$responseText"
                error.textSize = 15f
                error.setTextColor(android.graphics.Color.RED)

                container.addView(error)
                return@runOnUiThread
            }

            try {

                val payments = org.json.JSONArray(responseText)

                if (payments.length() == 0) {

                    val empty = android.widget.TextView(this)

                    empty.text = "No Pending Payments Found."
                    empty.textSize = 18f

                    container.addView(empty)
                    return@runOnUiThread
                }

                for (i in 0 until payments.length()) {

                    val payment = payments.getJSONObject(i)

                    val requestId =
                        payment.optString("request_id")

                    val email =
                        payment.optString("customer_email")

                    val plan =
                        payment.optString("plan_name")

                    val period =
                        payment.optString("billing_period")

                    val amount =
                        payment.optDouble("amount", 0.0)

                    val utr =
                        payment.optString("utr")

                    val date =
                        payment.optString("requested_at")

                    val card = android.widget.LinearLayout(this)

                    card.orientation =
                        android.widget.LinearLayout.VERTICAL

                    card.setPadding(
                        dp(12),
                        dp(12),
                        dp(12),
                        dp(12)
                    )

                    val details = android.widget.TextView(this)

                    details.text =
                        "CUSTOMER: $email\n\n" +
                        "PLAN: $plan\n" +
                        "BILLING: ${period.uppercase()}\n" +
                        "AMOUNT: ₹${amount.toLong()}\n" +
                        "UTR: $utr\n" +
                        "DATE: $date"

                    details.textSize = 15f
                    details.setTextColor(
                        android.graphics.Color.BLACK
                    )

                    card.addView(details)

                    val buttons = android.widget.LinearLayout(this)

                    buttons.orientation =
                        android.widget.LinearLayout.HORIZONTAL

                    val approveButton =
                        android.widget.Button(this)

                    approveButton.text = "APPROVE"

                    val rejectButton =
                        android.widget.Button(this)

                    rejectButton.text = "REJECT"

                    buttons.addView(
                        approveButton,
                        android.widget.LinearLayout.LayoutParams(
                            0,
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            1f
                        )
                    )

                    buttons.addView(
                        rejectButton,
                        android.widget.LinearLayout.LayoutParams(
                            0,
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            1f
                        )
                    )

                    card.addView(buttons)

                    container.addView(card)

                    approveButton.setOnClickListener {

                        android.app.AlertDialog.Builder(this)
                            .setTitle("Approve Payment?")
                            .setMessage(
                                "Verify the actual transaction before approval.\n\n" +
                                "Customer: $email\n" +
                                "Amount: ₹${amount.toLong()}"
                            )
                            .setNegativeButton("CANCEL", null)
                            .setPositiveButton("APPROVE") { _, _ ->

                                processAdminPayment(
                                    "approve_payalert_payment",
                                    requestId,
                                    "Payment verified by admin",
                                    container
                                )
                            }
                            .show()
                    }

                    rejectButton.setOnClickListener {

                        val reasonInput =
                            android.widget.EditText(this)

                        reasonInput.hint = "Enter rejection reason"

                        android.app.AlertDialog.Builder(this)
                            .setTitle("Reject Payment")
                            .setView(reasonInput)
                            .setNegativeButton("CANCEL", null)
                            .setPositiveButton("REJECT") { _, _ ->

                                val reason =
                                    reasonInput.text.toString().trim()

                                if (reason.length < 3) {

                                    android.widget.Toast.makeText(
                                        this,
                                        "Enter rejection reason",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()

                                } else {

                                    processAdminPayment(
                                        "reject_payalert_payment",
                                        requestId,
                                        reason,
                                        container
                                    )
                                }
                            }
                            .show()
                    }

                    val divider =
                        android.view.View(this)

                    divider.layoutParams =
                        android.widget.LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            dp(1)
                        )

                    divider.setBackgroundColor(
                        android.graphics.Color.LTGRAY
                    )

                    container.addView(divider)
                }

            } catch (e: Exception) {

                val error = android.widget.TextView(this)

                error.text = "Payment data error: ${e.message}"
                error.setTextColor(android.graphics.Color.RED)

                container.addView(error)
            }
        }

    }.start()
}


private fun processAdminPayment(
    functionName: String,
    requestId: String,
    adminNote: String,
    container: android.widget.LinearLayout
) {

    Thread {

        var success = false
        var responseText = ""

        try {

            val url = java.net.URL(
                "$supabaseUrl/rest/v1/rpc/$functionName"
            )

            val connection =
                url.openConnection() as java.net.HttpURLConnection

            connection.requestMethod = "POST"
            connection.doOutput = true

            connection.setRequestProperty(
                "apikey",
                supabaseAnonKey
            )

            connection.setRequestProperty(
                "Authorization",
                "Bearer ${authAccessToken.orEmpty()}"
            )

            connection.setRequestProperty(
                "Content-Type",
                "application/json"
            )

            val body = org.json.JSONObject().apply {
                put("p_request_id", requestId)
                put("p_admin_note", adminNote)
            }

            connection.outputStream.use {
                it.write(body.toString().toByteArray())
            }

            val code = connection.responseCode

            val stream =
                if (code in 200..299) {
                    connection.inputStream
                } else {
                    connection.errorStream
                }

            responseText = stream?.bufferedReader()
                ?.use { it.readText() } ?: ""

            success = code in 200..299

            connection.disconnect()

        } catch (e: Exception) {

            responseText = e.message ?: "Network error"
        }

        runOnUiThread {

            if (success) {

                android.widget.Toast.makeText(
                    this,
                    if (functionName == "approve_payalert_payment")
                        "Payment Approved. Subscription Activated!"
                    else
                        "Payment Rejected Successfully",
                    android.widget.Toast.LENGTH_LONG
                ).show()

                loadAdminPendingPayments(container)

            } else {

                android.app.AlertDialog.Builder(this)
                    .setTitle("Payment Action Failed")
                    .setMessage(responseText)
                    .setPositiveButton("OK", null)
                    .show()
            }
        }
    }.start()
}

// ONLINE UPDATE CHECK FUNCTION
private fun checkForAppUpdate(updateButton: TextView) {
    updateButton.apply {
    text = "CHECKING..."
    isEnabled = false
    backgroundTintList =
        android.content.res.ColorStateList.valueOf(
            android.graphics.Color.GRAY
        )
}

    Toast.makeText(
        this,
        "Checking for updates...",
        Toast.LENGTH_SHORT
    ).show()

    thread {

        try {
            val apiUrl = URL(
                "https://api.github.com/repos/Shiv261294/PayAlertAI/releases/latest"
            )

            val connection =
                apiUrl.openConnection() as HttpURLConnection

            connection.connectTimeout = 15000
            connection.readTimeout = 15000
            connection.setRequestProperty(
                "Accept",
                "application/vnd.github+json"
            )

            val response = connection.inputStream
                .bufferedReader()
                .use { it.readText() }

            connection.disconnect()

            val release = JSONObject(response)

            val latestVersion = release
                .getString("tag_name")
                .removePrefix("v")

            val assets = release.getJSONArray("assets")

            var downloadUrl = ""

            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)

                if (asset.getString("name") == "app-release.apk") {
                    downloadUrl =
                        asset.getString("browser_download_url")
                    break
                }
            }

            val currentVersion = packageManager
                .getPackageInfo(packageName, 0)
                .versionName ?: "1.0"

            fun versionParts(version: String): List<Int> {
                return version.split(".").map {
                    it.toIntOrNull() ?: 0
                }
            }

            val latestParts = versionParts(latestVersion)
            val currentParts = versionParts(currentVersion)

            var comparison = 0

            for (i in 0 until maxOf(
                latestParts.size,
                currentParts.size
            )) {

                val latest = latestParts.getOrElse(i) { 0 }
                val current = currentParts.getOrElse(i) { 0 }

                if (latest > current) {
                    comparison = 1
                    break
                }

                if (latest < current) {
                    comparison = -1
                    break
                }
            }

            runOnUiThread {

                if (comparison > 0 && downloadUrl.isNotEmpty()) {
                    updateButton.apply {
    text = "UPDATE AVAILABLE"
    isEnabled = true
    backgroundTintList =
        android.content.res.ColorStateList.valueOf(
            android.graphics.Color.parseColor("#F59E0B")
        )
}

                    AlertDialog.Builder(this)
                        .setTitle("PayAlert AI Update Available")
                        .setMessage(
                            "New Version: $latestVersion\n" +
                            "Current Version: $currentVersion\n\n" +
                            "Download and install the latest update?"
                        )
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("UPDATE") { _, _ ->

                            downloadAndInstallPayAlert(downloadUrl)

                        }
                        .show()

                } else if (comparison <= 0) {
                    updateButton.apply {
    text = "UP TO DATE"
    isEnabled = true
    backgroundTintList =
        android.content.res.ColorStateList.valueOf(
            android.graphics.Color.parseColor("#16A34A")
        )
                    }

                    AlertDialog.Builder(this)
                        .setTitle("PayAlert AI")
                        .setMessage(
                            "Your app is already up to date.\n" +
                            "Version: $currentVersion"
                        )
                        .setPositiveButton("OK", null)
                        .show()

                } else {

                    AlertDialog.Builder(this)
                        .setTitle("Update Error")
                        .setMessage("APK file not found in GitHub Release.")
                        .setPositiveButton("OK", null)
                        .show()
                }
            }

        } catch (e: Exception) {

            runOnUiThread {
                updateButton.apply {
    text = "RETRY UPDATE"
    isEnabled = true
    backgroundTintList =
        android.content.res.ColorStateList.valueOf(
            android.graphics.Color.GRAY
        )
                }
                AlertDialog.Builder(this)
                    .setTitle("Update Check Failed")
                    .setMessage(e.message ?: "Unable to check updates.")
                    .setPositiveButton("OK", null)
                    .show()
            }
        }
    }
}


// DOWNLOAD AND INSTALL APK
private fun downloadAndInstallPayAlert(downloadUrl: String) {

    if (
        android.os.Build.VERSION.SDK_INT >=
        android.os.Build.VERSION_CODES.O &&
        !packageManager.canRequestPackageInstalls()
    ) {

        AlertDialog.Builder(this)
            .setTitle("Installation Permission")
            .setMessage(
                "Please allow PayAlert AI to install updates."
            )
            .setPositiveButton("Settings") { _, _ ->

                val intent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:$packageName")
                )

                startActivity(intent)
            }
            .setNegativeButton("Cancel", null)
            .show()

        return
    }

    thread {

        try {
            runOnUiThread {
                Toast.makeText(
                    this,
                    "Downloading PayAlert AI Update...",
                    Toast.LENGTH_LONG
                ).show()
            }

            val connection =
                URL(downloadUrl).openConnection() as HttpURLConnection

            connection.connectTimeout = 20000
            connection.readTimeout = 30000
            connection.instanceFollowRedirects = true

            connection.connect()

            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                throw Exception("APK download failed: ${connection.responseCode}")
            }

            val directory = getExternalFilesDir(
                Environment.DIRECTORY_DOWNLOADS
            ) ?: throw Exception("Download folder unavailable")

            if (!directory.exists()) {
                directory.mkdirs()
            }

            val apkFile = File(directory, "payalert-update.apk")

            connection.inputStream.use { input ->
                FileOutputStream(apkFile).use { output ->
                    input.copyTo(output)
                }
            }

            connection.disconnect()

            if (!apkFile.exists() || apkFile.length() == 0L) {
                throw Exception("Downloaded APK is empty")
            }

            runOnUiThread {

                try {
                    val apkUri = FileProvider.getUriForFile(
                        this,
                        "com.payalert.ai.fileprovider",
                        apkFile
                    )

                    val installIntent = Intent(
                        Intent.ACTION_VIEW
                    ).apply {
                        setDataAndType(
                            apkUri,
                            "application/vnd.android.package-archive"
                        )

                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }

                    startActivity(installIntent)

                } catch (e: Exception) {

                    AlertDialog.Builder(this)
                        .setTitle("Installation Failed")
                        .setMessage(e.message ?: "Unable to open installer.")
                        .setPositiveButton("OK", null)
                        .show()
                }
            }

        } catch (e: Exception) {

            runOnUiThread {
                AlertDialog.Builder(this)
                    .setTitle("Download Failed")
                    .setMessage(e.message ?: "Unable to download APK.")
                    .setPositiveButton("OK", null)
                    .show()
            }
        }
        }
}

private fun validateDeviceSession() {

    if (isValidatingDeviceSession) return

    val accessToken = authAccessToken ?: return
    val deviceId = authDeviceSessionId

    if (deviceId.isNullOrBlank()) {
        clearAuthSession()
        recreate()
        return
    }

    isValidatingDeviceSession = true

    Thread {
        var sessionReplaced = false

        try {
            val url = URL(
                "$supabaseUrl/functions/v1/validate-device-session"
            )

            val connection = url.openConnection() as HttpURLConnection

            try {
                connection.requestMethod = "POST"
                connection.connectTimeout = 15000
                connection.readTimeout = 15000
                connection.doOutput = true

                connection.setRequestProperty(
                    "Content-Type", "application/json"
                )

                connection.setRequestProperty(
                    "apikey", supabaseAnonKey
                )

                connection.setRequestProperty(
                    "Authorization", "Bearer $accessToken"
                )

                val request = JSONObject().apply {
                    put("device_session_id", deviceId)
                }

                connection.outputStream.use {
                    it.write(request.toString().toByteArray(Charsets.UTF_8))
                }

                val responseCode = connection.responseCode

                val responseText = (
                    if (responseCode in 200..299)
                        connection.inputStream
                    else
                        connection.errorStream
                    )?.bufferedReader()?.use { it.readText() } ?: ""

                if (responseText.isNotBlank()) {
                    val response = JSONObject(responseText)

                    if (
                        response.optBoolean("valid", false).not() &&
                        response.optString("reason") == "SESSION_REPLACED"
                    ) {
                        sessionReplaced = true
                    }
                }

            } finally {
                connection.disconnect()
            }

        } catch (e: Exception) {
            android.util.Log.e(
                "PayAlertAI",
                "Device validation network error",
                e
            )
        }

        runOnUiThread {
            isValidatingDeviceSession = false

            if (sessionReplaced) {
                clearAuthSession()
                android.widget.Toast.makeText(
                    this,
                    "Your account is now active on another mobile. Please login again.",
                    android.widget.Toast.LENGTH_LONG
                ).show()

                recreate()
            }
        }

    }.start()
}

}
