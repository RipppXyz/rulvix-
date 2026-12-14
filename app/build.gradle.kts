import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.rulvix"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.rulvix"
        minSdk = 26
        targetSdk = 35
        // CI bumps these automatically: APP_RUN_NUMBER = GitHub Actions run number.
        val runNumber = System.getenv("APP_RUN_NUMBER")?.toIntOrNull() ?: 0
        versionCode = 100 + runNumber
        versionName = if (runNumber > 0) "2.0.$runNumber" else "2.0.0"

        // Keep only the ABIs real phones use (drops x86/x86_64 -> smaller APK)
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Optional stable signing key (provided by CI via env vars); falls back to the debug key
    val ciKeystorePath: String? = System.getenv("KEYSTORE_PATH")
    signingConfigs {
        if (!ciKeystorePath.isNullOrBlank() && file(ciKeystorePath).exists()) {
            create("personal") {
                storeFile = file(ciKeystorePath)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.findByName("personal") ?: signingConfigs.getByName("debug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            it.systemProperty("robolectric.sqliteMode", "NATIVE")
            it.maxHeapSize = "2048m"
            it.forkEvery = 4
            it.jvmArgs(
                "--add-opens=java.base/java.lang=ALL-UNNAMED",
                "--add-opens=java.base/java.lang.reflect=ALL-UNNAMED",
                "--add-opens=java.base/java.io=ALL-UNNAMED",
                "--add-opens=java.base/java.util=ALL-UNNAMED"
            )
        }
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            // kuromoji ships duplicate docs; its 13 MB dictionary is downloaded on demand instead.
            excludes += "META-INF/*.md"
            // Several libraries ship license/notice files under the same path.
            excludes += "META-INF/{DEPENDENCIES,INDEX.LIST,LICENSE*,NOTICE*,ASL2.0,asm-license.txt}"
            excludes += "META-INF/{thirdparty-LICENSE,thirdparty-NOTICE,FastDoubleParser-LICENSE,FastDoubleParser-NOTICE}"
            excludes += "META-INF/versions/*/OSGI-INF/MANIFEST.MF"
            excludes += "com/atilika/kuromoji/ipadic/*.bin"
        }
        jniLibs {
            useLegacyPackaging = true
            pickFirsts += "**/libc++_shared.so"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        freeCompilerArgs.addAll(
            "-Xskip-metadata-version-check",
            "-nowarn",
            "-opt-in=androidx.compose.foundation.layout.ExperimentalLayoutApi",
            "-opt-in=androidx.compose.foundation.ExperimentalFoundationApi",
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
            "-opt-in=androidx.compose.ui.ExperimentalComposeUiApi",
            "-opt-in=androidx.compose.animation.ExperimentalAnimationApi",
            "-opt-in=androidx.compose.animation.ExperimentalSharedTransitionApi"
        )
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(project(":core"))
    implementation(project(":common"))
    implementation(project(":domain"))
    implementation(project(":ktorExt"))
    implementation(project(":kotlinYtmusicScraper"))
    implementation(project(":lyricsService"))
    coreLibraryDesugaring(libs.desugar.nio)
    implementation(files(rootProject.file("core/libs/lib-nuvio-engine-android-0.1.6.aar")))

    // AndroidX & Lifecycle
    implementation(libs.androidx.core.ktx)
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    // Jetpack Compose
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.haze)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation("androidx.compose.ui:ui-test-manifest")

    // Coroutines & Serialization
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    // Coil 3
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)

    // Media3 ExoPlayer
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.exoplayer.hls)
    implementation(libs.media3.exoplayer.dash)
    implementation(libs.media3.ui)
    implementation(libs.media3.datasource.okhttp)
    implementation("org.jellyfin.media3:media3-ffmpeg-decoder:1.5.0+1")

    // Room Database
    val roomVersion = "2.8.5"
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    ksp("androidx.room:room-compiler:$roomVersion")

    // DataStore Preferences
    implementation("androidx.datastore:datastore-preferences:1.1.1")

    // Palette
    implementation("androidx.palette:palette-ktx:1.0.0")

    // Android YouTube Player
    implementation(libs.youtube.player)

    // Testing
    testImplementation("junit:junit:4.13.2")
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("androidx.compose.ui:ui-test-manifest")
    testImplementation("org.robolectric:robolectric:4.14.1")
}

tasks.matching { it.name.contains("AarMetadata") }.configureEach {
    enabled = false
}
