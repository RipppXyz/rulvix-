plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.android.kotlin.multiplatform.library) apply false
}

allprojects {
    configurations.all {
        resolutionStrategy {
            // PipePipe and Brave ship different nanojson commits; Brave needs the newer API.
            force("com.github.TeamNewPipe:nanojson:c7a6c1c08d16b6d5ecded34758e6415e07be2166")
            // Kotaml and Kaml provide the same classes; keep one.
            eachDependency {
                if (requested.group == "com.charleskorn.kaml" && requested.name.startsWith("kaml")) {
                    useTarget("io.heapy.kotaml:${requested.name.replaceFirst("kaml", "kotaml")}:0.114.0")
                }
            }
        }
    }
}
