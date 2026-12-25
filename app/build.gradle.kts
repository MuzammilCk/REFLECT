plugins {
    id("com.android.application") version "8.7.3"
    id("org.jetbrains.kotlin.android") version "2.0.21"
}

android {
    namespace = "com.reflect.launcher"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.reflect.launcher"
        minSdk = 30
        targetSdk = 35
        versionCode = 1
        versionName = "001"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    jvmToolchain(17)
}
