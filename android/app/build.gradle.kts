plugins {
    id("com.android.application")
}

android {
    namespace = "de.theunknown.client"
    compileSdk = 35

    defaultConfig {
        applicationId = "de.theunknown.client"
        minSdk = 24
        targetSdk = 35
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionName = "0.1." + (System.getenv("GITHUB_RUN_NUMBER") ?: "0")
    }

    // Fester Debug-Schluessel (Android-Standard, Passwort "android"), damit
    // eine neue APK ueber die alte installiert werden kann.  Kein Geheimnis.
    signingConfigs {
        getByName("debug") {
            storeFile = file("../debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // .wasm/.data unkomprimiert, damit die WebView sie direkt lesen kann.
    androidResources {
        noCompress += listOf("wasm", "data")
    }
}

dependencies {
    implementation("androidx.webkit:webkit:1.12.1")
}
