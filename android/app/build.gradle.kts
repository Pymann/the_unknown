plugins {
    id("com.android.application")
}

// versionCode muss bei jedem neuen Bau steigen, sonst lehnt Android das Update
// ab.  Quelle: data/build/version.txt, geschrieben vom pre_compilation-Hook
// tools/hooks/build_version.aiml beim WASM-Bau (Zeile 1 versionCode = Minuten
// seit 2026-01-01 laut Commit-Zeit, Zeile 2 lesbarer Name).  Fehlt die Datei,
// rechnet Gradle dasselbe aus der Commit-Zeit von HEAD.  APK_VERSION_CODE
// ueberschreibt.
fun git(vararg args: String): String? = try {
    providers.exec { commandLine("git", *args) }.standardOutput.asText.get().trim()
        .ifEmpty { null }
} catch (e: Exception) {
    null
}
val versionDatei = rootProject.file("../data/build/version.txt")
val versionZeilen: List<String> =
    if (versionDatei.isFile) versionDatei.readLines().map { it.trim() } else emptyList()
val apkVersionCode: Int = System.getenv("APK_VERSION_CODE")?.toIntOrNull()
    ?: versionZeilen.getOrNull(0)?.toIntOrNull()
    ?: run {
        val sekunden = git("log", "-1", "--format=%ct")?.toLongOrNull()
            ?: (System.currentTimeMillis() / 1000)
        ((sekunden - 1767225600L) / 60L).toInt().coerceAtLeast(1000)
    }
val apkVersionName: String = versionZeilen.getOrNull(1)?.ifEmpty { null }
    ?: "v0.1.0 build $apkVersionCode (${git("rev-parse", "--short=7", "HEAD") ?: "local"})"

android {
    namespace = "de.theunknown.client"
    compileSdk = 35

    defaultConfig {
        applicationId = "de.theunknown.client"
        minSdk = 24
        targetSdk = 35
        versionCode = apkVersionCode
        versionName = apkVersionName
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
