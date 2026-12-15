// Build tools for both SkyFart and the Profile Viewer. Everything here is on the classpath of the build scripts, so those
// apply the plugins without a version.
plugins {
    `kotlin-dsl`
}

repositories {
    gradlePluginPortal()
    maven("https://maven.kikugie.dev/snapshots")
    maven("https://maven.teamresourceful.com/repository/maven-public/")
}

fun plugin(provider: Provider<PluginDependency>): Provider<String> = provider.map {
    "${it.pluginId}:${it.pluginId}.gradle.plugin:${it.version}"
}


dependencies {
    implementation(libs.meowdding.resources)
    implementation(libs.gson)
    implementation("org.jetbrains.kotlin:kotlin-stdlib")
    implementation(libs.kotlin.stdlib)
    implementation(libs.kotlin.gradle.plugin)
    implementation(libs.kotlin.gradle.plugin.api)
    implementation(plugin(libs.plugins.kotlin.symbol.processor))
    implementation(plugin(libs.plugins.meowdding.auto.mixins))
    implementation(libs.compose.gradle.plugin)
    implementation(plugin(libs.plugins.fabric.loom))
    implementation("dev.kikugie.stonecutter:dev.kikugie.stonecutter.gradle.plugin:0.10-alpha.8")
}
