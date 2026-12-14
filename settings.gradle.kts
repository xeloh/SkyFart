pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
        maven("https://maven.fabricmc.net/")
        maven("https://maven.kikugie.dev/snapshots")
        maven("https://maven.kikugie.dev/releases")
    }

    val loom_version = providers.gradleProperty("loom_version").get()
    val kotlin_version = providers.gradleProperty("kotlin_version").get()

    plugins {
        id("net.fabricmc.fabric-loom") version loom_version
        kotlin("jvm") version kotlin_version
        kotlin("plugin.compose") version kotlin_version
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
