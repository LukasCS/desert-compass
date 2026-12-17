plugins {
    kotlin("multiplatform")
}

kotlin {
    jvm()
    @OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
    wasmJs {
        nodejs()
    }
    sourceSets {
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}

// Re-measures the accuracy figure in the README against a reference CSV (see tools/prove.py).
tasks.register<JavaExec>("proveSun") {
    group = "verification"
    description = "Compares the Sun's position with a reference CSV: -Pcsv=FILE -Plat=LAT -Plon=LON"
    val jvmMain = kotlin.jvm().compilations.getByName("main")
    dependsOn(jvmMain.compileTaskProvider)
    classpath = files(jvmMain.output.allOutputs, jvmMain.runtimeDependencyFiles)
    mainClass.set("cl.lukascs.desertcompass.astro.ProveMainKt")
    args = listOf(
        (project.findProperty("csv") ?: "").toString(),
        (project.findProperty("lat") ?: "-20.2141").toString(),
        (project.findProperty("lon") ?: "-70.1524").toString(),
    )
}
