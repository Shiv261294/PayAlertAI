plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.payalert.ai"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.payalert.ai"
        minSdk = 23
        targetSdk = 35

        versionCode = 1
        versionName = "1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {

    implementation("com.msg91.lib:sendotp:1.0.0")

    // Secure APK FileProvider
    implementation("androidx.core:core-ktx:1.15.0")
}
