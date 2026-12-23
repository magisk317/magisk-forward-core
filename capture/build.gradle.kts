plugins { id("magisk.android.library") }

android { namespace = "io.github.magisk317.forward.capture" }

dependencies {
    implementation(project(":magisk-forward-core:contract"))
    implementation("io.github.magisk317.kit:xposed-kit:1.0.1")
    implementation("io.github.magisk317.kit:xposed-logging:1.0.1")
    implementation("io.github.magisk317.kit:xposed-runtime:1.0.1")
    implementation("io.github.magisk317.kit:xposed-capability:1.0.1")
    compileOnly(libs.libxposed.api)
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}
