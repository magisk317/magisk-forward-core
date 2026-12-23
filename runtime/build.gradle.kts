plugins { id("magisk.android.library") }

android {
    namespace = "io.github.magisk317.forward.runtime"
    defaultConfig { missingDimensionStrategy("distribution", "github") }
}
// Dual-shape project coordinates: standalone (this repository's own build)
// includes the kit modules at flat paths (:engine-api and :sender-api keep
// the api modules' artifact names unique, see settings); host inclusion
// nests them under :magisk-forward-core. Returns the path string; call it as
// project(kitPath(...)) so the dependency stays a coordinate, not a Project
// object (Project-notation is a Gradle 10 removal).
fun kitPath(flat: String, nested: String = flat) =
    if (rootProject.name == "magisk-forward-core") ":$flat" else ":magisk-forward-core:$nested"

dependencies {
    api(project(kitPath("contract")))
    implementation(project(kitPath("engine")))
    implementation(project(kitPath("db")))
    implementation("io.github.magisk317.kit:xposed-logging:1.0.1")
    implementation("io.github.magisk317.kit:xposed-runtime:1.0.1")
    implementation("io.github.magisk317.kit:xposed-contract:1.0.1")
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

// Standalone publication (see the root build): a host include must not get
// kit publications injected into its own project graph.
if (rootProject.name == "magisk-forward-core") {
    apply(plugin = "magisk.maven.publish")
}
