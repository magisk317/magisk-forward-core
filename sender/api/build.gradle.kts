plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.kotlin.serialization)
    id(libs.plugins.kotlin.parcelize.get().pluginId)
}
// Dual-shape project coordinates: standalone (this repository's own build)
// includes the kit modules at flat paths (:engine-api and :sender-api keep
// the api modules' artifact names unique, see settings); host inclusion
// nests them under :magisk-forward-core. Returns the path string; call it as
// project(kitPath(...)) so the dependency stays a coordinate, not a Project
// object (Project-notation is a Gradle 10 removal).
fun kitPath(flat: String, nested: String = flat) =
    if (rootProject.name == "magisk-forward-core") ":$flat" else ":magisk-forward-core:$nested"

kotlin {
    jvm()

    android {
        namespace = "io.github.magisk317.forward.sender.api"
        compileSdk(project.magiskCompileSdk())
        buildToolsVersion = libs.versions.buildTools.get()
        minSdk = libs.versions.minSdk.get().toInt()
    }

    sourceSets {
        commonMain.dependencies {
            api(project(kitPath("contract")))
            api(project(kitPath("engine-api", "engine:api")))
            api(libs.kotlinx.serialization.json)
            api(libs.kotlinx.coroutines.core)
        }
        androidMain.dependencies {
            implementation("io.github.magisk317.kit:xposed-logging:1.0.1")
            implementation(libs.androidx.core.ktx)
        }
    }
}

dependencies {
    add("jvmTestImplementation", libs.junit.jupiter)
    add("jvmTestRuntimeOnly", libs.junit.platform.launcher)
}

// Standalone publication (see the root build): a host include must not get
// kit publications injected into its own project graph.
if (rootProject.name == "magisk-forward-core") {
    apply(plugin = "magisk.maven.publish")
}
