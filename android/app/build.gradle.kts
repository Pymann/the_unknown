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

    // Fester Schluessel (selbst erzeugt, Passwort "android", kein Geheimnis),
    // damit eine neue APK ueber die alte installiert werden kann.  Signiert
    // mit v1+v2+v3, damit jeder Paketinstaller die APK annimmt.
    signingConfigs {
        create("spiel") {
            storeFile = file("../debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
            enableV1Signing = true
            enableV2Signing = true
            enableV3Signing = true
        }
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("spiel")
        }
        getByName("debug") {
            signingConfig = signingConfigs.getByName("spiel")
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
