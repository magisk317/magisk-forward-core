plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.kotlin.serialization)
    id(libs.plugins.kotlin.parcelize.get().pluginId)
}

kotlin {
    jvm()

    android {
        namespace = "io.github.magisk317.forward.engine.api"
        compileSdk(project.magiskCompileSdk())
        buildToolsVersion = libs.versions.buildTools.get()
        minSdk = libs.versions.minSdk.get().toInt()
    }

    sourceSets {
        commonMain.dependencies {
            api(project(":magisk-forward-core:contract"))
            api(libs.kotlinx.coroutines.core)
            api(libs.kotlinx.serialization.json)
    api(libs.kotlinx.datetime)
        }
        androidMain.dependencies {
    implementation("io.github.magisk317.kit:xposed-contract:1.0.1")
            implementation(libs.androidx.core.ktx)
        }
    }
}
