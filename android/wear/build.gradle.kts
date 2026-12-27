plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.urifridland.crossfitter.wear"
    compileSdk { version = release(37) { minorApiLevel = 2 } }

    defaultConfig {
        // The data layer only connects apps with the same ID and signature.
        applicationId = "com.urifridland.crossfitter"
        minSdk = 30
        targetSdk = 36
        // Google Play needs different version codes for the phone and watch apps under one ID.
        versionCode = 1_000_001
        versionName = "1.0"
    }

    val keystore = providers.gradleProperty("crossfitterKeystore").orNull
    signingConfigs {
        if (keystore != null) create("release") {
            storeFile = file(keystore)
            storePassword = providers.gradleProperty("crossfitterKeystorePassword").get()
            keyAlias = "crossfitter"
            keyPassword = storePassword
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures { compose = true }
}

dependencies {
    implementation(project(":core"))
    implementation(platform(libs.compose.bom))
    implementation(libs.wear.material3)
    implementation(libs.wear.foundation)
    implementation(libs.wear.navigation)
    implementation(libs.activity.compose)
    implementation(libs.coroutines.android)
    implementation(libs.play.wearable)
}
