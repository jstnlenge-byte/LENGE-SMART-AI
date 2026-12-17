plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.lenge.smartai"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.lenge.smartai"
        minSdk = 26
        targetSdk = 33
        versionCode = 4
        versionName = "1.3"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
