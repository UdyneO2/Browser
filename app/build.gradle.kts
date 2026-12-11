plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.udyneos.browserm"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.udyneos.browserm"
        minSdk = 29
        targetSdk = 35
        versionCode = 6
        versionName = "0.1.5-beta"
        ndk { abiFilters += "arm64-v8a" }
    }

    // Release signing uses app/beta.keystore when it exists (CI creates it; see the workflow).
    // Override with UDY_KS_PASS / UDY_KS_ALIAS when you supply your own keystore.
    val betaKeystore = file("beta.keystore")
    signingConfigs {
        if (betaKeystore.exists()) {
            create("beta") {
                storeFile = betaKeystore
                storePassword = System.getenv("UDY_KS_PASS") ?: "android"
                keyAlias = System.getenv("UDY_KS_ALIAS") ?: "beta"
                keyPassword = System.getenv("UDY_KS_PASS") ?: "android"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (betaKeystore.exists()) signingConfig = signingConfigs.getByName("beta")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }

    packaging {
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "/META-INF/*.version", "DebugProbesKt.bin", "kotlin-tooling-metadata.json")
        jniLibs.useLegacyPackaging = false
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.webkit:webkit:1.12.1")
    implementation("androidx.media3:media3-exoplayer:1.5.0")
    implementation("androidx.media3:media3-exoplayer-hls:1.5.0")
    implementation("androidx.media3:media3-exoplayer-dash:1.5.0")
    implementation("androidx.media3:media3-ui:1.5.0")
    // UniFFI-generated Kotlin talks to the Rust core through JNA.
    implementation("net.java.dev.jna:jna:5.15.0@aar")
}
