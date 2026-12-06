plugins {
    id("com.android.application")
}

android {
    namespace = "org.morningbrief.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "org.morningbrief.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 26
        versionName = "0.9.0-test.1"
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
