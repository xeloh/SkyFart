pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
        maven("https://maven.fabricmc.net/")
        maven("https://maven.kikugie.dev/snapshots")
        maven("https://maven.kikugie.dev/releases")
        maven("https://maven.teamresourceful.com/repository/maven-public/")
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
    id("dev.kikugie.stonecutter") version "0.10-alpha.8"
}

rootProject.name = "skyfart"

// First entry is the version the sources in src/ are written for (the "VCS" version).
val versions = listOf("26.3", "26.2")

stonecutter {
    create(rootProject) {
        versions.forEach { version(it) }
        vcsVersion = versions.first()
    }
}

// Profile Viewer libraries: gradle/libs.versions.toml, and gradle/<mc>.versions.toml for those that differ by version.
dependencyResolutionManagement {
    versionCatalogs {
        versions.forEach {
            create("libs${it.replace(".", "")}") { from(files("gradle/${it.replace(".", "_")}.versions.toml")) }
        }
    }
}
