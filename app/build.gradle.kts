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

    versionCode = 2
    versionName = "1.1"
}

signingConfigs {
    create("release") {
        storeFile = file("release.jks")
        storeType = "PKCS12"
        storePassword = System.getenv("KEYSTORE_PASSWORD")
        keyAlias = System.getenv("KEY_ALIAS")
        keyPassword = System.getenv("KEY_PASSWORD")
    }
}

buildTypes {
    getByName("release") {
        signingConfig = signingConfigs.getByName("release")
        isMinifyEnabled = false
    }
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
implementation("androidx.core:core-ktx:1.15.0")
}
