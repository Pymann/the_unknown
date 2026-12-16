plugins {
    id("com.android.application")
}

// versionCode muss bei jedem neuen Bau steigen, sonst lehnt Android das Update
// ab.  Quelle: Commit-Zeit von HEAD in Minuten seit 2026-01-01 - gleich, ob
// GitHub Actions oder eine lokale Umgebung baut (frueher: GITHUB_RUN_NUMBER,
// lokal immer 1).  APK_VERSION_CODE ueberschreibt, falls kein git da ist.
fun git(vararg args: String): String? = try {
    providers.exec { commandLine("git", *args) }.standardOutput.asText.get().trim()
        .ifEmpty { null }
} catch (e: Exception) {
    null
}
val commitSekunden: Long = git("log", "-1", "--format=%ct")?.toLongOrNull()
    ?: (System.currentTimeMillis() / 1000)
val apkVersionCode: Int = System.getenv("APK_VERSION_CODE")?.toIntOrNull()
    ?: ((commitSekunden - 1767225600L) / 60L).toInt().coerceAtLeast(1000)
val apkCommit: String = git("rev-parse", "--short=7", "HEAD") ?: "lokal"

android {
    namespace = "de.theunknown.client"
    compileSdk = 35

    defaultConfig {
        applicationId = "de.theunknown.client"
        minSdk = 24
        targetSdk = 35
        versionCode = apkVersionCode
        versionName = "0.1.$apkVersionCode-$apkCommit"
    }

    // Fester Schluessel (selbst erzeugt, Passwort "android", kein Geheimnis;
    // das Repo ist privat), damit eine neue APK ueber die alte installiert
    // werden kann.  Nie austauschen: ein neuer Schluessel zwingt jeden Spieler
    // zur Deinstallation.  apk.yml prueft den Fingerabdruck.  Signiert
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
