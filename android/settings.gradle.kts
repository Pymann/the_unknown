// Android-Huelle fuer den WASM-Client: eine WebView, die out/client_web aus
// den App-Assets laedt.  Gebaut von .github/workflows/apk.yml.
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "the_unknown"
include(":app")
