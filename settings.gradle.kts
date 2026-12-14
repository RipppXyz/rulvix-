pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io")
        maven("https://raw.githubusercontent.com/bravepipeproject/maven-repo/master/repository")
    }
}
rootProject.name = "Rulvix"
include(":core", ":app")

// Music engine modules copied from SimpMusic (GPL-3.0).
listOf("common", "domain", "ktorExt", "kotlinYtmusicScraper", "lyricsService").forEach {
    include(":$it")
    project(":$it").projectDir = file("music/$it")
}
