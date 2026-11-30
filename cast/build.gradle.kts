plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "de.peaktv.cast"
    compileSdk = 34
    defaultConfig {
        applicationId = "de.peaktv.cast"
        minSdk = 19
        targetSdk = 19
        versionCode = 6
        versionName = "V.6"
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_1_8; targetCompatibility = JavaVersion.VERSION_1_8 }
    kotlinOptions { jvmTarget = "1.8" }
    lint { checkReleaseBuilds = false; abortOnError = false }
}

dependencies {
    // QR code for pairing the phone; 3.3.x is the last line that runs on Android 4.4
    implementation("com.google.zxing:core:3.3.3")
}
