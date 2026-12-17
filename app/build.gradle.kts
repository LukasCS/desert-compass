plugins {
    kotlin("multiplatform")
}

kotlin {
    @OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
    wasmJs {
        outputModuleName.set("desertcompass")
        browser {
            commonWebpackConfig {
                outputFileName = "desertcompass.js"
            }
        }
        binaries.executable()
    }
    sourceSets {
        wasmJsMain.dependencies {
            implementation(project(":astro"))
            implementation("org.jetbrains.kotlinx:kotlinx-browser:0.5.0")
        }
    }
}
