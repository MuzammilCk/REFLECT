plugins {
    id("com.android.application") version "8.7.3"
    id("org.jetbrains.kotlin.android") version "2.0.21"
}
android {
    namespace = "com.reflect.home"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.reflect.home"
        minSdk = 30
        targetSdk = 35
        versionCode = 5
        versionName = "005"
        testInstrumentationRunner = "com.reflect.home.test.ArcChecks"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
kotlin { jvmToolchain(17) }
