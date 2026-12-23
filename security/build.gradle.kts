plugins {
    id("magisk.android.library")
}

android {
    namespace = "io.github.magisk317.forward.security"
    // The distribution flavor axis was retired here for Wave 3: nothing in
    // this module reads BuildConfig or carries flavor-specific sources, so
    // the axis only forced a second (play) artifact of identical code. The
    // sender module keeps the axis; it has real per-channel sources.
}

dependencies {
    // The cipher types are aliases into the kit's backup security package and
    // are re-exported to consumers (sender), so the dependency must stay api.
    api("io.github.magisk317.kit:xposed-backup:1.0.1")
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

// Standalone publication (see the root build): a host include must not get
// kit publications injected into its own project graph.
if (rootProject.name == "magisk-forward-core") {
    apply(plugin = "magisk.maven.publish")
}
