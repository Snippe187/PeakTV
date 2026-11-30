plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "de.peaktv.launcher"
    compileSdk = 34
    defaultConfig {
        applicationId = "de.peaktv.launcher"
        minSdk = 19
        targetSdk = 19
        versionCode = 17
        ndk { abiFilters += "armeabi-v7a" } // the box; keeps the TLS library small
        versionName = "V.17"
    }
    buildTypes {
        release { isMinifyEnabled = true; isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt")) }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_1_8; targetCompatibility = JavaVersion.VERSION_1_8 }
    kotlinOptions { jvmTarget = "1.8" }
    lint { checkReleaseBuilds = false; abortOnError = false }
}

dependencies {
    // modern TLS for Android 4.4 (its own cannot connect to GitHub)
    implementation("org.conscrypt:conscrypt-android:2.5.2")
}
