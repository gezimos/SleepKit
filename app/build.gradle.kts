plugins {
    alias(libs.plugins.android.application)
}

android {
    // Change both to a package name of your own before you publish your fork.
    namespace = "com.example.sleepscreen"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.example.sleepscreen"
        minSdk = 33
        targetSdk = 36
        versionCode = 1
        versionName = "0.1"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

// No dependencies: the Android framework only.
