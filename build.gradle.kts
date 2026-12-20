import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

// Applied by Stonecutter to every version project (versions/26.2, versions/26.3).
// The Profile Viewer (me.owdding.skyblockpv) adds buildSrc, the code generators and the libraries marked below.
plugins {
    id("net.fabricmc.fabric-loom")
    kotlin("jvm")
    kotlin("plugin.compose")
    id("museum-data")
    id("versioned-catalogues")
    id("me.owdding.auto-mixins")
    id("me.owdding.resources")
    id("com.google.devtools.ksp")
}

val minecraftVersion = property("minecraft_version") as String
val modId = property("mod_id") as String
val modName = property("mod_name") as String

version = "${property("mod_version")}+$minecraftVersion"
group = property("maven_group") as String

/** The client edition adds src/private to the jar. The public one is built as if that folder did not exist. */
val clientEdition = when (val edition = property("edition")) {
    "public" -> false
    "client" -> true
    else -> throw GradleException("edition must be public or client, not $edition")
}

base { archivesName.set(if (clientEdition) "$modName-Client" else if (findProperty("dev_tools") == "true") "$modName-Dev" else modName) }

// Files that cannot be shared between Minecraft versions (shaders, access widener).
val versionedResources = rootProject.file("src/versioned/$minecraftVersion")

sourceSets.main {
    resources.srcDir(versionedResources)
}

/** The developer tools in src/dev (`/sf dev`, the self-test). Never in the public jars; -Pdev_tools=true adds them to a dev client. */
val devTools = clientEdition || findProperty("dev_tools") == "true"
val devSources: SourceSet? = if (!devTools) null else sourceSets.create("dev") {
    compileClasspath += sourceSets.main.get().output + sourceSets.main.get().compileClasspath
    sourceSets.main.get().runtimeClasspath += output
}

// Its own source set, compiled against main: main can never use anything in it.
val privateSources: SourceSet? = if (!clientEdition) null else sourceSets.create("private") {
    compileClasspath += sourceSets.main.get().output + sourceSets.main.get().compileClasspath
    devSources?.let { compileClasspath += it.output }
    sourceSets.main.get().runtimeClasspath += output
}
// The Profile Viewer's code generators are for main only; here they would write an empty second module list.
if (devTools) tasks.configureEach { if (name == "kspPrivateKotlin" || name == "kspDevKotlin") enabled = false }

repositories {
    mavenCentral()
    google()
    maven("https://pkgs.dev.azure.com/djtheredstoner/DevAuth/_packaging/public/maven/v1") {
        content { includeGroup("me.djtheredstoner") }
    }

    // Profile Viewer libraries
    fun scopedMaven(url: String, vararg groups: String) = maven(url) { content { groups.forEach(::includeGroupAndSubgroups) } }
    scopedMaven(
        "https://maven.teamresourceful.com/repository/maven-public/",
        "earth.terrarium", "com.teamresourceful", "tech.thatgravyboat", "me.owdding", "com.terraformersmc",
    )
    scopedMaven("https://repo.hypixel.net/repository/Hypixel", "net.hypixel")
    scopedMaven("https://api.modrinth.com/maven", "maven.modrinth")
    scopedMaven("https://maven.nucleoid.xyz/", "eu.pb4")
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

    // Profile Viewer: shipped inside the jar as mods of their own, so another mod's newer copy is used instead if there is one.
    val skyblockApi = "tech.thatgravyboat:skyblock-api-$minecraftVersion"
    val meowddingLib = "me.owdding.meowdding-lib:meowdding-lib-$minecraftVersion"
    implementation(versionedCatalog["skyblockapi"]) { capabilities { requireCapability(skyblockApi) } }
    include(versionedCatalog["skyblockapi"]) { capabilities { requireCapability(skyblockApi) } }
    implementation(versionedCatalog["meowdding.lib"]) { capabilities { requireCapability(meowddingLib) } }
    include(versionedCatalog["meowdding.lib"]) { capabilities { requireCapability(meowddingLib) } }
    // Not included: meowdding-lib already contains the same jar.
    implementation(versionedCatalog["placeholders"])
    for (library in listOf("resourceful.lib", "resourceful.config", "resourceful.configkt", "olympus")) {
        implementation(versionedCatalog[library])
        include(versionedCatalog[library])
    }
    implementation(versionedCatalog["mixinconstraints"])
    for (generator in listOf("meowdding.ktmodules", "meowdding.ktcodecs")) {
        compileOnly(versionedCatalog[generator])
        ksp(versionedCatalog[generator])
    }
}

ksp {
    arg("meowdding.project_name", "SkyBlockPv")
    arg("meowdding.package", "me.owdding.skyblockpv.generated")
}

// Writes skyblockpv.mixins.json from the mixins in this package; SkyFart's own list is src/main/resources/skyfart.mixins.json.
autoMixins {
    mixinPackage = "me.owdding.skyblockpv.mixin"
    projectName = "skyblockpv"
}

compactingResources {
    basePath = "repo"
    pathDirectory = "../../src"
    configureTask(tasks.named<AbstractCopyTask>("processResources").get())
}

configurations.named("include") {
    dependencies.addAllLater(provider {
        bundled.resolvedConfiguration.resolvedArtifacts.map { project.dependencies.create(it.moduleVersion.id.toString()) }
    })
}

loom {
    accessWidenerPath.set(versionedResources.resolve("$modId.accesswidener"))

    if (devTools) mods.register(modId) {
        sourceSet(sourceSets.main.get())
        devSources?.let { sourceSet(it) }
        privateSources?.let { sourceSet(it) }
    }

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

// Lets src/dev and src/private use what is `internal` in main. (associateWith does it with the jar, which contains them.)
if (devSources != null) tasks.named<KotlinCompile>("compileDevKotlin") { friendPaths.from(sourceSets.main.get().output) }
if (privateSources != null) tasks.named<KotlinCompile>("compilePrivateKotlin") { friendPaths.from(sourceSets.main.get().output, devSources!!.output) }

tasks.withType<KotlinCompile>().configureEach {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_25)
        allWarningsAsErrors.set(true)
        optIn.addAll("tech.thatgravyboat.skyblockapi.api.events.remote.SkyBlockPvRequired", "kotlin.time.ExperimentalTime")
        freeCompilerArgs.addAll("-Xnullability-annotations=@org.jspecify.annotations:warn", "-Xcontext-sensitive-resolution")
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
    "rlib" to versionedCatalog.versions["resourceful-lib"].toString(),
    "olympus" to versionedCatalog.versions["olympus"].toString(),
    "sbapi" to versionedCatalog.versions["skyblockapi"].toString(),
    "mlib" to versionedCatalog.versions["meowdding.lib"].toString(),
    "rconfigkt" to versionedCatalog.versions["resourceful.configkt"].toString(),
    "rconfig" to versionedCatalog.versions["resourceful-config"].toString(),
)

tasks.processResources {
    val replacements = modJsonReplacements
    inputs.properties(replacements)
    filesMatching("fabric.mod.json") { expand(replacements) }
    inputs.property("edition", clientEdition)
    inputs.property("devTools", devTools)
    // The entrypoints and mixins of the developer tools and of the client edition.
    if (devTools) doLast {
        val file = destinationDir.resolve("fabric.mod.json")
        @Suppress("UNCHECKED_CAST")
        val json = groovy.json.JsonSlurper().parse(file) as MutableMap<String, Any>
        @Suppress("UNCHECKED_CAST")
        val entrypoints = json["entrypoints"] as MutableMap<String, Any>
        @Suppress("UNCHECKED_CAST")
        val mixins = json["mixins"] as MutableList<Any>
        fun add(entrypoint: String, value: String, mixin: String) {
            entrypoints[entrypoint] = listOf(mapOf("adapter" to "kotlin", "value" to value))
            mixins.add(mixin)
        }
        add("skyfart:dev", "com.skyfart.dev.DevEntrypoint", "skyfart-dev.mixins.json")
        if (clientEdition) add("skyfart:addon", "com.skyfart.edition.Extras", "skyfart-private.mixins.json")
        file.writeText(groovy.json.JsonOutput.prettyPrint(groovy.json.JsonOutput.toJson(json)))
    }
    from(rootProject.file("src/lang")) {
        include("*.json")
        into("assets/skyblock-pv/lang")
    }
}

tasks.jar {
    // Only its own files: the plugins for the Profile Viewer put their data into every source set.
    if (clientEdition) devSources?.let { from(it.output) { include("com/skyfart/dev/**", "com/skyfart/mixin/dev/**", "skyfart-dev.mixins.json") } }
    privateSources?.let { from(it.output) { include("com/skyfart/edition/**", "skyfart-private.mixins.json") } }
    from(rootProject.file("LICENSE")) { rename { "LICENSE_$modName" } }
    from(rootProject.file("COPYING")) { rename { "COPYING_$modName" } }
    from(rootProject.file("LICENSE_SkyBlockPv.md"))
    from(rootProject.file("LICENSE_Apache-2.0.txt"))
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
