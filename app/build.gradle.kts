plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

base.archivesName.set("fahadapp")   // APK file name: fahadapp-debug.apk / fahadapp-release.apk

android {
    namespace = "com.mareana.launcher"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.mareana.launcher"
        minSdk = 26
        targetSdk = 34
        // CI sets BITBUCKET_BUILD_NUMBER so every pipeline run gets a higher versionCode.
        versionCode = (System.getenv("BITBUCKET_BUILD_NUMBER") ?: "1").toInt()
        versionName = "1.0.${System.getenv("BITBUCKET_BUILD_NUMBER") ?: "0"}"
    }

    signingConfigs {
        // Release signing is optional: only enabled when the keystore env vars are provided (e.g. Bitbucket repo variables).
        val ksPath = System.getenv("KEYSTORE_PATH")
        if (ksPath != null && file(ksPath).exists()) {
            create("release") {
                storeFile = file(ksPath)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
}
