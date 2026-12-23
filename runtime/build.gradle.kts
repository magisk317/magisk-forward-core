plugins { id("magisk.android.library") }

android {
    namespace = "io.github.magisk317.forward.runtime"
    defaultConfig { missingDimensionStrategy("distribution", "github") }
}

dependencies {
    api(project(":magisk-forward-core:contract"))
    implementation(project(":magisk-forward-core:engine"))
    implementation(project(":magisk-forward-core:db"))
    implementation("io.github.magisk317.kit:xposed-logging:1.0.1")
    implementation("io.github.magisk317.kit:xposed-runtime:1.0.1")
    implementation("io.github.magisk317.kit:xposed-contract:1.0.1")
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}
