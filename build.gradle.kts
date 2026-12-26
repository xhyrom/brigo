import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import org.gradle.api.plugins.ExtraPropertiesExtension
import org.gradle.kotlin.dsl.named
import xyz.wagyourtail.unimined.api.UniminedExtension
import xyz.wagyourtail.unimined.api.minecraft.task.RemapJarTask

plugins {
    id("java")
    id("idea")
    id("me.modmuss50.mod-publish-plugin") version "0.8.4"
    id("xyz.wagyourtail.unimined") version "1.4.2-SNAPSHOT" apply false
    id("com.github.johnrengelman.shadow") version "8.1.1" apply false
}

val baseName: String = property("archives_base_name") as String
val supportedMinecraftVersions: String = property("supported_minecraft_versions") as String
val modId: String = property("mod_id") as String
val modVersion: String = property("mod_version") as String

@Suppress("UNCHECKED_CAST")
val brigoTargets: List<Map<String, Any?>> =
    gradle.extensions.getByType(ExtraPropertiesExtension::class.java)
        .get("brigoTargets") as List<Map<String, Any?>>

version = modVersion
group = "dev.xhyrom.brigo"

allprojects {
    repositories {
        maven("https://libraries.minecraft.net/")
    }
}

subprojects {
    val target = brigoTargets.firstOrNull {
        ":targets:${it["minecraft"]}-${it["loader"]}" == path
    }
    val isModProject = target != null

    apply(plugin = "java")
    if (isModProject) {
        apply(plugin = "me.modmuss50.mod-publish-plugin")
        apply(plugin = "com.github.johnrengelman.shadow")
    }

    project.version = rootProject.version
    project.group = rootProject.group

    repositories {
        mavenCentral()
        maven("https://repo.spongepowered.org/maven/")
        maven("https://repo.sleeping.town/")
        maven("https://raw.githubusercontent.com/BleachDev/cursed-mappings/main/")
    }

    if (isModProject) {
        base {
            archivesName.set("${baseName}_${name}-${modVersion}+${supportedMinecraftVersions}")
        }

        tasks.processResources {
            inputs.property("version", modVersion)
            inputs.property("mod_id", modId)

            filesMatching(listOf("mcmod.info", "fabric.mod.json", "${modId}.mixins.json")) {
                expand(inputs.properties)
            }
        }
    }

    tasks.withType<ShadowJar>().configureEach {
        // Forge 1.12.2's old ASM cannot parse Java 9+ module descriptors.
        exclude("META-INF/versions/**")
        exclude("module-info.class")
        exclude("**/module-info.class")
    }

    if (isModProject) {
        configurations.create("shadowBundle")

        sourceSets.main {
            output.setResourcesDir(sourceSets.main.flatMap { it.java.classesDirectory })
        }

        tasks.named<ShadowJar>("shadowJar") {
            configurations = listOf(project.configurations.getByName("shadowBundle"))
            archiveFileName = "${base.archivesName.get()}-all.jar"
            doLast {
                configurations.forEach {
                    println("Copying dependencies into mod: ${it.files}")
                }
            }

            from("${project.rootDir}/LICENSE") {
                into("")
            }

            relocate("org.tinylog", "dev.xhyrom.brigo.shadow.tinylog")
            relocate("com.mojang.brigadier", "dev.xhyrom.brigo.shadow.brigadier")

            mergeServiceFiles()
        }
    }

    if (target != null) {
        val minecraft = target["minecraft"] as String
        val loader = target["loader"] as String
        val mcp = target["mcp"] as String

        base {
            archivesName.set("${baseName}_${loader}-${modVersion}+${minecraft}")
        }

        apply(plugin = "xyz.wagyourtail.unimined")

        sourceSets.main {
            java.srcDir(rootProject.file("versions/$minecraft/shared/src/main/java"))
            resources.srcDir(rootProject.file("versions/$minecraft/shared/src/main/resources"))
        }

        val unimined = extensions.getByType(UniminedExtension::class.java)

        unimined.minecraft {
            version(minecraft)

            when (loader) {
                "forge" -> minecraftForge {
                    loader(target["forge"] as String)
                    mixinConfig("${modId}.mixins.json")
                }
                "fabric" -> legacyFabric {
                    loader(target["fabricLoader"] as String)
                }
                "ornithe" -> ornitheFabric {
                    loader(target["fabricLoader"] as String)
                }
                else -> error("Unknown loader $loader for $path")
            }

            mappings {
                searge()
                mcp("stable", mcp)
            }

            defaultRemapJar = true
        }

        repositories {
            when (loader) {
                "forge" -> maven("https://jitpack.io")
                "fabric" -> unimined.legacyFabricMaven()
                "ornithe" -> unimined.ornitheMaven()
            }
        }

        // Apple Silicon JNA/LWJGL compatibility for Legacy Fabric dev runs.
        if (loader == "fabric" &&
            (System.getProperty("os.name") ?: "").startsWith("Mac") &&
            System.getProperty("os.arch") in listOf("aarch64", "arm64")
        ) {
            configurations.configureEach {
                resolutionStrategy.force(
                    "net.java.dev.jna:jna:5.14.0",
                    "net.java.dev.jna:jna-platform:5.14.0",
                    "org.lwjgl.lwjgl:lwjgl:2.9.4+legacyfabric.18",
                    "org.lwjgl.lwjgl:lwjgl_util:2.9.4+legacyfabric.18",
                    "org.lwjgl.lwjgl:lwjgl-platform:2.9.4+legacyfabric.18"
                )

                resolutionStrategy.dependencySubstitution {
                    substitute(module("ca.weblite:java-objc-bridge"))
                        .using(module("ca.weblite:java-objc-bridge:1.1"))
                        .withoutClassifier()
                }
            }
        }

        dependencies {
            "implementation"(project(":libs:lattice"))
            "shadowBundle"(project(":libs:lattice"))
            "shadowBundle"("org.tinylog:tinylog-impl:2.7.0")
            "compileOnly"("org.spongepowered:mixin:0.7.11-SNAPSHOT")

            when (loader) {
                "forge" -> {
                    val unimixins = target["unimixins"] as String
                    "implementation"(unimixins) { isTransitive = false }
                }
                "ornithe" -> {
                    val osl = target["osl"] as String
                    for (module in unimined.osl(minecraft, osl)) {
                        "modImplementation"(module)
                    }
                }
            }
        }

        if (loader == "forge") {
            tasks.withType<Jar>().configureEach {
                manifest.attributes.run {
                    this["FMLCorePluginContainsFMLMod"] = "true"
                    this["ForceLoadAsMod"] = "true"
                    this["TweakClass"] = "org.spongepowered.asm.launch.MixinTweaker"
                    this["MixinConfigs"] = "${modId}.mixins.json"
                }
            }
        }

        tasks.named<RemapJarTask>("remapJar") {
            dependsOn(tasks.named("shadowJar"))
            asJar {
                inputFile.set(tasks.named<ShadowJar>("shadowJar").get().archiveFile)
                archiveFileName = "${base.archivesName.get()}.jar"
            }
        }

        tasks.build {
            dependsOn(tasks.named("remapJar"))
        }

        // Apple Silicon compatibility for Legacy Fabric client dev runs.
        if (loader == "fabric" &&
            (System.getProperty("os.name") ?: "").startsWith("Mac") &&
            System.getProperty("os.arch") in listOf("aarch64", "arm64")
        ) {
            tasks.withType<JavaExec>().configureEach {
                if (name == "runClient") {
                    javaLauncher.set(javaToolchains.launcherFor {
                        languageVersion.set(JavaLanguageVersion.of(17))
                    })

                    jvmArgs(
                        "-XstartOnFirstThread",
                        "-Djava.awt.headless=true"
                    )
                }
            }
        }
    }

    tasks.withType(JavaCompile::class) {
        options.encoding = "UTF-8"
    }

    java {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8

        toolchain.languageVersion = JavaLanguageVersion.of(8)
    }
}

publishMods {
    type = STABLE
    changelog = getLatestChangelog()
    version = "${modVersion}+${supportedMinecraftVersions}"

    val versions = listOf(
        "1.12",
        "1.12.1",
        "1.12.2",
    )

    val curseforgeToken = providers.gradleProperty("curseforge.token")
        .orElse(providers.environmentVariable("CURSEFORGE_TOKEN"))

    val modrinthToken = providers.gradleProperty("modrinth.token")
        .orElse(providers.environmentVariable("MODRINTH_TOKEN"))

    val cfOptions = curseforgeOptions {
        accessToken.set(curseforgeToken)
        projectId.set("1312795")
        minecraftVersions.addAll(versions)
        clientRequired.set(true)
        serverRequired.set(true)
    }

    val mrOptions = modrinthOptions {
        accessToken.set(modrinthToken)
        projectId.set("aUlP5oV2")
        minecraftVersions.addAll(versions)
    }

    // Temporary 1.12.2-only publishing blocks; Task 11 expands this to every target.
    curseforge("curseforgeForge") {
        from(cfOptions)

        val proj = project(":targets:1.12.2-forge")
        val remapJarProvider = proj.provider {
            proj.tasks.named<RemapJarTask>("remapJar")
                .flatMap { it.asJar.archiveFile }
        }.flatMap { it }

        file.set(remapJarProvider)
        displayName = "Brigo Forge ${modVersion}+1.12.2"

        modLoaders.add("forge")
        requires("unimixins")
    }

    modrinth("modrinthFabric") {
        from(mrOptions)

        val proj = project(":targets:1.12.2-fabric")
        val remapJarProvider = proj.provider {
            proj.tasks.named<RemapJarTask>("remapJar")
                .flatMap { it.asJar.archiveFile }
        }.flatMap { it }

        file.set(remapJarProvider)
        displayName = "Brigo Fabric ${modVersion}+1.12.2"

        modLoaders.add("legacy-fabric")
        requires {
            slug = "legacy-fabric-api"
        }
    }

    modrinth("modrinthOrnithe") {
        from(mrOptions)

        val proj = project(":targets:1.12.2-ornithe")
        val remapJarProvider = proj.provider {
            proj.tasks.named<RemapJarTask>("remapJar")
                .flatMap { it.asJar.archiveFile }
        }.flatMap { it }

        file.set(remapJarProvider)
        displayName = "Brigo Ornithe ${modVersion}+1.12.2"

        modLoaders.add("ornithe")
        requires {
            slug = "osl"
        }
    }

    modrinth("modrinthForge") {
        from(mrOptions)

        val proj = project(":targets:1.12.2-forge")
        val remapJarProvider = proj.provider {
            proj.tasks.named<RemapJarTask>("remapJar")
                .flatMap { it.asJar.archiveFile }
        }.flatMap { it }

        file.set(remapJarProvider)
        displayName = "Brigo Forge ${modVersion}+1.12.2"

        modLoaders.add("forge")

        requires("unimixins")
    }
}

fun getLatestChangelog(): String {
    val lines = rootProject.rootDir.resolve("CHANGELOG.md").readLines()
    val changelogLines = mutableListOf<String>()
    var inSegment = false

    for (line in lines) {
        if (line.startsWith("## ")) {
            if (inSegment) break  // next segment started, stop reading
            inSegment = true
        }
        if (inSegment) {
            changelogLines += line
        }
    }

    return changelogLines.joinToString("\n").trim()
}

tasks.register("viewLatestChangelog") {
    group = "documentation"
    description = "Print the topmost single version section from the full CHANGELOG.md file."

    doLast {
        println(getLatestChangelog())
    }
}