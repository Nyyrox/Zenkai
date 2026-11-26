import java.io.FileInputStream
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.nyyrox.zenkai.helper"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.nyyrox.zenkai.helper"
        minSdk = 26
        targetSdk = 36
        versionCode = 103
        versionName = "1.0.3"
        setProperty("archivesBaseName", "ZenkaiHelper")
    }

    signingConfigs {
        getByName("debug") {
            val localDbg = file("debug.keystore")
            val parentDbg = rootProject.file("../app/debug.keystore")
            storeFile = if (localDbg.exists()) localDbg else parentDbg
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        create("release") {
            val ksPropsFile = listOf(
                rootProject.file("keystore.properties"),
                rootProject.file("../keystore.properties"),
            ).firstOrNull { it.exists() }
            val properties = Properties()
            if (ksPropsFile != null) {
                FileInputStream(ksPropsFile).use { properties.load(it) }
            }

            val storeFilePath = System.getenv("KEYSTORE_FILE")
                ?: System.getenv("RELEASE_KEYSTORE_FILE")
                ?: properties.getProperty("storeFile")
                ?: "keystore/zenkai-release.jks"
            val candidates = listOf(
                file(storeFilePath),
                rootProject.file(storeFilePath),
                rootProject.file("../$storeFilePath"),
            )
            candidates.firstOrNull { it.exists() }?.let { storeFile = it }

            storePassword = System.getenv("KEYSTORE_PASSWORD")
                ?: System.getenv("RELEASE_KEYSTORE_PASSWORD")
                ?: properties.getProperty("storePassword")
            keyAlias = System.getenv("KEY_ALIAS")
                ?: System.getenv("RELEASE_KEY_ALIAS")
                ?: properties.getProperty("keyAlias")
            keyPassword = System.getenv("KEY_PASSWORD")
                ?: System.getenv("RELEASE_KEY_PASSWORD")
                ?: properties.getProperty("keyPassword")

            enableV1Signing = true
            enableV2Signing = true
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debug")
        }
        val releaseSigning = signingConfigs.getByName("release")
        release {
            isMinifyEnabled = false
            isDebuggable = false
            signingConfig = if (releaseSigning.storeFile?.exists() == true && !releaseSigning.storePassword.isNullOrEmpty()) {
                releaseSigning
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }

    applicationVariants.all {
        outputs.all {
            val output = this as? com.android.build.gradle.api.ApkVariantOutput
            if (output != null) {
                output.outputFileName = "ZenkaiHelper.apk"
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        buildConfig = true
    }
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.squareup.okhttp3:okhttp:5.1.0")
    implementation("org.jsoup:jsoup:1.18.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
}
