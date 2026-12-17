// Android app (APK). Written for the laptop: not built where this repository was made, because the Android SDK and
// Google's Maven repository could not be downloaded there. It compiles the same Kotlin sources as the web page
// (astro) and the Compose screen (composeApp/src/commonMain), so the phone shows exactly what the browser shows.
plugins {
    id("com.android.application") version "8.12.0"
    kotlin("android")
    kotlin("plugin.compose")
}

android {
    namespace = "cl.lukascs.desertcompass.android"
    compileSdk = 36
    defaultConfig {
        applicationId = "cl.lukascs.desertcompass"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }
    sourceSets["main"].java.srcDirs(
        "src/main/kotlin",
        "../astro/src/commonMain/kotlin",
        "../composeApp/src/commonMain/kotlin",
    )
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildTypes {
        release {
            // Signed with the debug key so the APK installs without an account or a keystore of its own.
            signingConfig = signingConfigs.getByName("debug")
        }
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    val bom = platform("androidx.compose:compose-bom:2025.06.00")
    implementation(bom)
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.activity:activity-compose:1.10.1")
}
