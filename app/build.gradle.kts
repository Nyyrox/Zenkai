import java.util.Properties
import java.io.FileInputStream

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.gms.google-services")
}

val dotEnvProps = Properties().apply {
    val envFile = rootProject.file(".env")
    if (envFile.exists()) {
        FileInputStream(envFile).use { stream ->
            stream.bufferedReader().forEachLine { rawLine ->
                val line = rawLine.trim()
                if (line.isNotEmpty() && !line.startsWith("#")) {
                    val eq = line.indexOf('=')
                    if (eq > 0) {
                        val k = line.substring(0, eq).trim()
                        var v = line.substring(eq + 1).trim()
                        if ((v.startsWith("\"") && v.endsWith("\"")) || (v.startsWith("'") && v.endsWith("'"))) {
                            v = v.substring(1, v.length - 1)
                        }
                        setProperty(k, v)
                    }
                }
            }
        }
    }
}

val localProps = Properties().apply {
    val lp = rootProject.file("local.properties")
    if (lp.exists()) FileInputStream(lp).use { load(it) }
}

fun cfg(key: String, default: String = ""): String =
    System.getenv(key)?.takeIf { it.isNotBlank() }
        ?: dotEnvProps.getProperty(key)?.takeIf { it.isNotBlank() }
        ?: localProps.getProperty(key)?.takeIf { it.isNotBlank() }
        ?: default

fun q(value: String): String = "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

android {
    namespace = "com.nyyrox.aniverse"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.nyyrox.aniverse"
        minSdk = 26
        targetSdk = 36
        versionCode = 184
        versionName = "1.7.7"
        setProperty("archivesBaseName", "ZENKAI")

        val siteHost = cfg("ZENKAI_SITE_HOST", "example.com")
        manifestPlaceholders["zenkaiSiteHost"] = siteHost

        buildConfigField("String", "SITE_HOST", q(siteHost))
        buildConfigField("String", "SITE_URL", q(cfg("VITE_SITE_URL", "https://$siteHost")))
        buildConfigField("String", "API_BASE_URL", q(cfg("ZENKAI_API_BASE")))
        buildConfigField("String", "ANILIST_CLIENT_ID", q(cfg("VITE_ANILIST_CLIENT_ID")))
        buildConfigField("String", "ANILIST_CLIENT_SECRET", q(cfg("ANILIST_CLIENT_SECRET")))
        buildConfigField("String", "SUPABASE_URL", q(cfg("VITE_SUPABASE_URL")))
        buildConfigField("String", "SUPABASE_ANON_KEY", q(cfg("VITE_SUPABASE_ANON_KEY")))
        buildConfigField("String", "TMDB_API_KEY", q(cfg("TMDB_API_KEY")))
        buildConfigField("String", "TMDB_BEARER_TOKEN", q(cfg("TMDB_BEARER_TOKEN")))
        buildConfigField("String", "STREAM_PROXY_URL", q(cfg("ZENKAI_STREAM_PROXY_URL")))
        buildConfigField("String", "MANGA_WORKER_URL", q(cfg("ZENKAI_MANGA_WORKER_URL")))
        buildConfigField("String", "MANGA_PROXY_URL", q(cfg("ZENKAI_MANGA_PROXY_URL")))
        buildConfigField("String", "DEKHO_WORKER_URL", q(cfg("ZENKAI_DEKHO_WORKER_URL")))
        buildConfigField("String", "MULTI_WORKER_URL", q(cfg("ZENKAI_MULTI_WORKER_URL")))
        buildConfigField("String", "ANIME_MAPPING_URL", q(cfg("ZENKAI_ANIME_MAPPING_URL")))
        buildConfigField("String", "BARRIER_TOKEN", q(cfg("ZENKAI_BARRIER")))
        buildConfigField("String", "DISCORD_APP_ID", q(cfg("DISCORD_APP_ID")))
        buildConfigField("String", "DISCORD_PUBLIC_KEY", q(cfg("DISCORD_PUBLIC_KEY")))
        buildConfigField("String", "DISCORD_CLIENT_ID", q(cfg("DISCORD_CLIENT_ID")))
        buildConfigField("String", "DISCORD_CLIENT_SECRET", q(cfg("DISCORD_CLIENT_SECRET")))
        buildConfigField("String", "DISCORD_BOT_TOKEN", q(cfg("DISCORD_BOT_TOKEN")))
        buildConfigField("String", "DISCORD_INVITE_CODE", q(cfg("DISCORD_INVITE_CODE")))
        buildConfigField("String", "DISCORD_GUILD_ID", q(cfg("DISCORD_GUILD_ID")))
        buildConfigField("String", "DISCORD_CHANNEL_ID", q(cfg("DISCORD_CHANNEL_ID")))
    }

    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        create("release") {
            val keystorePropertiesFile = rootProject.file("keystore.properties")
            val properties = Properties()
            if (keystorePropertiesFile.exists()) {
                FileInputStream(keystorePropertiesFile).use { properties.load(it) }
            }

            val storeFilePath = System.getenv("KEYSTORE_FILE")
                ?: System.getenv("RELEASE_KEYSTORE_FILE")
                ?: properties.getProperty("storeFile")
                ?: "keystore/zenkai-release.jks"
            val resolvedStore = rootProject.file(storeFilePath)
            if (resolvedStore.exists()) {
                storeFile = resolvedStore
            } else if (file(storeFilePath).exists()) {
                storeFile = file(storeFilePath)
            }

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
                output.outputFileName = "ZENKAI.apk"
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
}

dependencies {
    // Keep dependencies compatible with compileSdk 36 / AGP 8.13.
    val composeBom = platform("androidx.compose:compose-bom:2026.02.01")
    implementation(composeBom)
    implementation("androidx.activity:activity-compose:1.12.0")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material3:material3-window-size-class")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.navigation:navigation-compose:2.9.8")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.4")
    implementation("io.coil-kt.coil3:coil-compose:3.3.0")
    implementation("io.coil-kt.coil3:coil-network-okhttp:3.3.0")
    implementation("io.coil-kt.coil3:coil-gif:3.3.0")
    implementation("com.github.penfeizhou.android.animation:apng:3.0.5")
    implementation("androidx.vectordrawable:vectordrawable-animated:1.2.0")
    implementation("com.squareup.okhttp3:okhttp:5.1.0")
    implementation("com.squareup.okhttp3:okhttp-dnsoverhttps:5.1.0")
    implementation("com.fasterxml.jackson.module:jackson-module-kotlin:2.13.1")
    implementation("org.mozilla:rhino:1.8.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("androidx.media3:media3-exoplayer:1.11.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.11.1")
    implementation("androidx.media3:media3-exoplayer-dash:1.11.1")
    implementation("androidx.media3:media3-exoplayer-rtsp:1.11.1")
    implementation("androidx.media3:media3-datasource-okhttp:1.11.1")
    implementation("androidx.media3:media3-ui:1.11.1")
    implementation("androidx.media3:media3-ui-compose-material3:1.11.1")
    implementation("androidx.media3:media3-session:1.11.1")
    implementation("io.github.anilbeesetti:nextlib-media3ext:1.11.1-0.19.0")
    implementation("org.jsoup:jsoup:1.18.3")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.datastore:datastore-preferences:1.1.0")
    implementation("androidx.startup:startup-runtime:1.2.0")
    implementation("androidx.documentfile:documentfile:1.0.1")

    // Haze — live backdrop blur for glass UI (Android 12+)
    implementation("dev.chrisbanes.haze:haze:1.7.2")

    // Supabase Kotlin SDK
    val supabaseBom = platform("io.github.jan-tennert.supabase:bom:3.1.4")
    implementation(supabaseBom)
    implementation("io.github.jan-tennert.supabase:auth-kt")
    implementation("io.github.jan-tennert.supabase:postgrest-kt")

    // Ktor engine (required by Supabase SDK)
    implementation("io.ktor:ktor-client-okhttp:3.1.3")

    // Kotlinx Serialization
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")

    // Sandboxed JavaScript Extension Engine (QuickJS for Nuvio/LNReader-style hot-updatable JS plugins)
    implementation("io.github.dokar3:quickjs-kt:1.0.5")

    // Chromecast & MediaRouter (In-App Cast Discovery + Remote Media Control)
    implementation("com.google.android.gms:play-services-cast-framework:22.0.0")
    implementation("androidx.mediarouter:mediarouter:1.7.0")

    // Google Play Services Auth (Native Android Google Sign-In)
    implementation("com.google.android.gms:play-services-auth:21.3.0")

    // AndroidX WorkManager (Background Notifications)
    implementation("androidx.work:work-runtime-ktx:2.9.1")

    // TV & Adaptive Navigation
    implementation("androidx.tv:tv-foundation:1.0.0-alpha12")
    implementation("androidx.tv:tv-material:1.0.0")
    implementation("androidx.compose.material3.adaptive:adaptive:1.0.0")
    implementation("androidx.compose.material3:material3-adaptive-navigation-suite:1.3.1")

    // Capacitor for React WebView integration
    implementation(project(":capacitor-android"))

    // Explicit transitive dependencies from capacitor-android (Groovy DSL -> Kotlin interop)
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.fragment:fragment:1.8.4")
    implementation("androidx.activity:activity:1.12.0")
    implementation("androidx.core:core:1.15.0")
    implementation("androidx.webkit:webkit:1.12.1")
    implementation("org.apache.cordova:framework:10.1.1")

    // CloudStream .cs3 extension runtime dependencies
    implementation("com.google.code.gson:gson:2.11.0")
    implementation("com.fleeksoft.ksoup:ksoup:0.2.2")
    implementation("org.jetbrains.kotlinx:kotlinx-datetime:0.6.2")
    implementation("org.conscrypt:conscrypt-android:2.5.2")
    implementation("com.google.android.material:material:1.12.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
