plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "app.g8se"
    compileSdk = 37

    defaultConfig {
        applicationId = "app.g8se"
        minSdk = 31
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    testImplementation(libs.kotlin.test.junit)
}
