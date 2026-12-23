plugins {
    base
    // Versioned aliases, not versionless ids: standalone the catalog is the
    // only carrier of these plugin versions (the gitlink shape got them for
    // free from the host root's classpath). Every fleet host catalog defines
    // the same alias names, so these lines evaluate in both shapes. The
    // parcelize and ksp markers back the versionless plugin requests the
    // api modules and magisk.android.room make at apply time.
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.android.kotlin.multiplatform.library) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.kotlin.parcelize) apply false
    alias(libs.plugins.ksp) apply false
    // dev.detekt is not a magisk.* id, so the settings resolutionStrategy
    // stamps no version for it; the catalog alias carries one for the
    // self-host gate below.
    alias(libs.plugins.detekt) apply false
    // Marker only: magisk.maven.publish is applied per module under the
    // standalone gate, and its version comes from the magisk.* resolution in
    // settings. This root is an aggregator (no library plugin, no
    // publication of its own).
    id("magisk.maven.publish") apply false
    // The distribution matrix the sender and security flavor axes compile.
    // Declared here as well: this project is the Gradle root only in the
    // standalone build. Under a host include the extension declared below
    // simply goes unused while the host's own magiskDistribution drives
    // magisk.android.distribution (the ui-kit root does the same).
    id("magisk.distribution.policy")
}

// Standalone build (this repository's own settings) vs host include. The
// publication family, the kit-wide group pinning and the detekt self-host
// gate are the standalone build's jobs; under a host include the host carries
// all three for these sources and an allprojects{} group here would rewrite
// the *host's* projects. Wave 3 retires the include path once xinyi-relay
// depends on the published io.github.magisk317.kit:forward-* artifacts.
val standalone = rootProject.name == "magisk-forward-core"

magiskDistribution {
    // The channel list the sender module's flavor axis compiles,
    // with the BuildConfig fields it actually reads (mirroring
    // xinyi-relay's declarations, its only forward-core host at Wave 3 time;
    // IS_CI_BUILD comes from magisk.android.common, COMMIT_HASH from the
    // distribution plugin). Hosts keep declaring their own wider matrices;
    // published artifacts carry the kit's field values for the shared
    // sender/security flavor variants. MATRIX_PLUGIN_SDK_VERSION pins the
    // matrix-rust-sdk version the E2EE plugin APK is expected to carry and
    // moves with this repository's catalog once the artifact owns the module.
    flavor("play") {
        buildConfigBoolean("ENABLE_SMS_CHANNEL", false)
        buildConfigBoolean("ALLOW_HTTP_WEBHOOK", true)
    }
    flavor("github") {
        buildConfigBoolean("ENABLE_SMS_CHANNEL", true)
        buildConfigBoolean("ALLOW_HTTP_WEBHOOK", true)
        buildConfigVersion("MATRIX_PLUGIN_SDK_VERSION", "matrix-sdk-android")
    }
}

if (standalone) {
    // The kit family group is pinned once here; the magisk.maven.publish
    // convention only names artifacts, never the family.
    group = "io.github.magisk317.kit"
    allprojects { group = "io.github.magisk317.kit" }

    // detekt self-hosting (Wave 3): while this kit was a gitlink every
    // consumer ran detekt over these sources with its own config;
    // standalone, the kit CI must carry the gate or the coverage silently
    // disappears. Wiring follows the ui-kit Wave 2 recipe.
    val catalog = libs
    // Project-receiver on purpose: a plain local fun would re-apply every
    // call to the script's own receiver (the root) instead of the closure's
    // subproject, silently leaving the modules unanalysed while the build
    // stays green. The config path is pinned to the root either way.
    fun Project.configureKitDetekt() {
        apply(plugin = "dev.detekt")
        extensions.configure<dev.detekt.gradle.extensions.DetektExtension> {
            autoCorrect = true
            parallel = true
            buildUponDefaultConfig = false
            config.setFrom(files("${rootProject.projectDir}/config/detekt/detekt.yml"))
        }
        dependencies {
            "detektPlugins"(catalog.detekt.rules.ktlint)
        }
        // detekt derives --jvm-target only from a KotlinJvmCompile task it can
        // see; AGP's built-in Kotlin exposes none, so pin the analysis target
        // to the bytecode this project emits (detekt's bundled rules allow
        // targets up to 28).
        tasks.withType<dev.detekt.gradle.Detekt>().configureEach {
            jvmTarget.set(catalog.versions.javaBytecode.get())
        }
        tasks.withType<dev.detekt.gradle.DetektCreateBaselineTask>().configureEach {
            jvmTarget.set(catalog.versions.javaBytecode.get())
        }
    }
    subprojects {
        pluginManager.withPlugin("com.android.library") { configureKitDetekt() }
        pluginManager.withPlugin("org.jetbrains.kotlin.multiplatform") { configureKitDetekt() }
        // AGP unit-test tasks default to JUnit4 discovery and the modules'
        // suites are Jupiter; the hosts wire the platform for the gitlink
        // shape through their own root-level test conventions, so the
        // standalone build carries it here (otherwise AGP 9's
        // failOnNoDiscoveredTests guard reports the Jupiter suites as empty).
        tasks.withType<Test>().configureEach {
            useJUnitPlatform()
        }
    }
}

val moduleNames = listOf("contract", "capture", "runtime", "engine", "engine/api", "sender", "sender/api", "net", "security", "db")

tasks.register("verifyModuleBoundaries") {
    group = "verification"
    description = "Verify the forwarding repository keeps infrastructure, domain and product boundaries separate."
    inputs.files(moduleNames.flatMap { name ->
        listOf(
            layout.projectDirectory.file("$name/build.gradle.kts"),
            fileTree(layout.projectDirectory.dir("$name/src")) { include("**/*.kt") },
        )
    })
}
