plugins {
    id("com.android.application")
}

android {
    namespace = "org.morningbrief.app"
    compileSdk = 35

    buildFeatures { buildConfig = true }
    defaultConfig {
        // An Imgur public application ID is optional. Never embed a client secret.
        val imgurId = System.getenv("IMGUR_CLIENT_ID")?.takeIf { it.matches(Regex("[a-zA-Z0-9]{5,40}")) }.orEmpty()
        buildConfigField("String", "IMGUR_CLIENT_ID", "\"$imgurId\"")
        applicationId = "org.morningbrief.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 28
        versionName = "0.9.0-test.3"
        testInstrumentationRunner = "org.morningbrief.app.ReleaseRegressionTests"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
