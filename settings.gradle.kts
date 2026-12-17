rootProject.name = "desert-compass"

pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
        google()
    }
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
        google()
    }
}

// astro: the sun, star and sky-drawing code (plain Kotlin, no outside libraries). app: the web page (Kotlin/Wasm
// drawing on an HTML canvas), the one in site/.
include(":astro", ":app")

// The Compose Multiplatform screen and the Android app need Google's Maven repository (androidx libraries), and the
// Android app also needs the Android SDK. Turn them on with -PwithCompose=true (see README, "Compose and Android").
val withCompose = providers.gradleProperty("withCompose").orNull == "true"
if (withCompose) {
    include(":composeApp")
    val sdk = System.getenv("ANDROID_HOME") ?: System.getenv("ANDROID_SDK_ROOT")
        ?: file("local.properties").takeIf { it.exists() }?.readLines()
            ?.firstOrNull { it.startsWith("sdk.dir=") }?.substringAfter("=")
    if (sdk != null) include(":androidApp")
}
