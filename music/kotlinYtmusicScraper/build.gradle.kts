// Copied from SimpMusic (GPL-3.0, github.com/maxrave-dev/SimpMusic), Android target only.
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    compilerOptions {
        freeCompilerArgs.addAll("-Xskip-metadata-version-check", "-Xexpect-actual-classes")
    }

    android {
        namespace = "com.maxrave.kotlinytmusicscraper"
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
            implementation(libs.okio)
            implementation(libs.ktor.client.logging)
            implementation(libs.ktor.serialization.kotlinx.xml)
            implementation(libs.ktor.serialization.kotlinx.protobuf)
            implementation(libs.ksoup.html)
            implementation(libs.ksoup.entities)
            // The app already ships QuickJS (core/libs/quickjs-kt.jar); compile against it only.
            compileOnly(libs.quickjs.kt)
        }
        androidMain.dependencies {
            implementation(kotlin("reflect"))
            implementation(libs.ffmpeg.kit.audio)
            implementation(libs.gson)
            implementation(libs.pipepipe.extractor)
            implementation(libs.brave.extractor)
            implementation(libs.okhttp)
        }
    }
}

tasks.matching { it.name.contains("AarMetadata") }.configureEach {
    enabled = false
}

// PipePipe pulls protobuf-java and Brave pulls protobuf-javalite; keep javalite only.
configurations.all {
    exclude(group = "com.google.protobuf", module = "protobuf-java")
}
