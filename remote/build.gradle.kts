plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "de.peaktv.remote"
    compileSdk = 34
    defaultConfig {
        applicationId = "de.peaktv.remote"
        minSdk = 26
        targetSdk = 34
        versionCode = 2
        versionName = "V.2"
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_1_8; targetCompatibility = JavaVersion.VERSION_1_8 }
    kotlinOptions { jvmTarget = "1.8" }
    lint { abortOnError = false }
}
