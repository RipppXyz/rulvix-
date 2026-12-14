// Copied from SimpMusic (GPL-3.0, github.com/maxrave-dev/SimpMusic), Android target only.
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    compilerOptions {
        freeCompilerArgs.addAll("-Xskip-metadata-version-check")
    }

    android {
        namespace = "org.simpmusic.lyrics"
        compileSdk {
            version = release(36)
        }
        minSdk = 26
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(project(":domain"))
            implementation(project(":common"))
            implementation(project(":ktorExt"))
            implementation(libs.kotlinx.datetime)
            implementation(libs.ktor.client.encoding)
            implementation(libs.ktor.client.content.negotiation)
            implementation(libs.ktor.serialization.kotlinx.json)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.kotaml)
            implementation(kotlin("reflect"))
        }
        androidMain.dependencies {
            implementation(libs.kuromoji.ipadic)
            implementation(libs.pinyin4j)
        }
    }
}

tasks.matching { it.name.contains("AarMetadata") }.configureEach {
    enabled = false
}
