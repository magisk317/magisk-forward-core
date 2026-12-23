plugins {
    id("magisk.android.library")
    id("magisk.android.distribution")
}

android {
    namespace = "io.github.magisk317.forward.security"

    buildFeatures {
        buildConfig = true
    }
}

dependencies {
    // The cipher types are aliases into the kit's backup security package and
    // are re-exported to consumers (sender), so the dependency must stay api.
    api("io.github.magisk317.kit:xposed-backup:1.0.1")
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}
