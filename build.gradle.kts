import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

// Applied by Stonecutter to every version project (versions/26.2, versions/26.3).
plugins {
    id("net.fabricmc.fabric-loom")
    kotlin("jvm")
    kotlin("plugin.compose")
}

val minecraftVersion = property("minecraft_version") as String
val modId = property("mod_id") as String
val modName = property("mod_name") as String

version = "${property("mod_version")}+$minecraftVersion"
group = property("maven_group") as String

base { archivesName.set(modName) }

// Files that cannot be shared between Minecraft versions (shaders, access widener).
val versionedResources = rootProject.file("src/versioned/$minecraftVersion")

sourceSets.main {
    resources.srcDir(versionedResources)
}

repositories {
    mavenCentral()
    google()
    maven("https://pkgs.dev.azure.com/djtheredstoner/DevAuth/_packaging/public/maven/v1") {
        content { includeGroup("me.djtheredstoner") }
    }
}

// Libraries shipped inside the mod jar (Compose runtime, as Odin does).
val bundled: Configuration = configurations.create("bundled")
configurations.implementation { extendsFrom(bundled) }

dependencies {
    minecraft("com.mojang:minecraft:$minecraftVersion")
    implementation("net.fabricmc:fabric-loader:${property("loader_version")}")
    implementation("net.fabricmc.fabric-api:fabric-api:${property("fabric_api_version")}")
    implementation("net.fabricmc:fabric-language-kotlin:${property("fabric_kotlin_version")}")

    // Fabric Language Kotlin already ships the Kotlin stdlib and kotlinx-coroutines.
    bundled("androidx.compose.runtime:runtime-desktop:${property("compose_runtime_version")}") {
        exclude("org.jetbrains.kotlin")
        exclude("org.jetbrains.kotlinx", "kotlinx-coroutines-core")
        exclude("org.jetbrains.kotlinx", "kotlinx-coroutines-core-jvm")
    }
}

configurations.named("include") {
    dependencies.addAllLater(provider {
        bundled.resolvedConfiguration.resolvedArtifacts.map { project.dependencies.create(it.moduleVersion.id.toString()) }
    })
}

loom {
    accessWidenerPath.set(versionedResources.resolve("$modId.accesswidener"))

    runConfigs.named("client") {
        generateRunConfig.set(true)
        runDirectory.set(rootProject.file("run"))
        jvmArguments.addAll("-Dfabric.modsFolder=mods-${project.property("minecraft_version")}")
        programArguments.addAll("--width", "1920", "--height", "1080")
    }
    runConfigs.named("server") {
        generateRunConfig.set(false)
    }
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
    withSourcesJar()
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(25)
}

tasks.withType<KotlinCompile>().configureEach {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_25)
    }
    // An early `return@key`/`return@...` in an inline Compose lambda can compile to a call the JVM rejects when the
    // class is loaded, which a normal build does not notice. Fail the build instead of the game.
    doLast {
        val broken = outputs.files.asFileTree.matching { include("**/*.class") }.files
            .filter { String(it.readBytes(), Charsets.ISO_8859_1).contains("\$\$\$\$\$NON_LOCAL_RETURN") }
        if (broken.isNotEmpty()) throw GradleException("Unresolved non-local return in: ${broken.joinToString { it.name }}")
    }
}

val modJsonReplacements = mapOf(
    "mod_id" to modId,
    "mod_name" to modName,
    "version" to project.version.toString(),
    "minecraft_range" to property("minecraft_range") as String,
    "loader_version" to property("loader_version") as String,
    "fabric_api_version" to property("fabric_api_version") as String,
    "fabric_kotlin_version" to property("fabric_kotlin_version") as String,
    "github_repo" to (findProperty("github_repo") as String?).orEmpty().trim(),
)

tasks.processResources {
    val replacements = modJsonReplacements
    inputs.properties(replacements)
    filesMatching("fabric.mod.json") { expand(replacements) }
}

tasks.jar {
    from(rootProject.file("LICENSE")) { rename { "LICENSE_$modName" } }
    from(rootProject.file("COPYING")) { rename { "COPYING_$modName" } }
    from(rootProject.file("THIRD_PARTY_NOTICES.md")) { rename { "THIRD_PARTY_NOTICES_$modName.md" } }
}

// Copy each version's jar to <root>/build/libs so both targets end up side by side.
tasks.named("build") {
    doLast {
        val jar = tasks.jar.get().archiveFile.get().asFile
        val target = rootProject.layout.buildDirectory.file("libs/${jar.name}").get().asFile
        target.parentFile.mkdirs()
        jar.copyTo(target, overwrite = true)
    }
}
