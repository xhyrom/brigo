import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import org.gradle.api.file.RegularFile
import org.gradle.api.plugins.ExtraPropertiesExtension
import org.gradle.api.provider.Provider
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
        val mcp = target["mcp"] as String?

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
                    if (minecraft == "1.5.2") {
                        customSearge = true
                    }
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
                if (minecraft == "1.4.7") {
                    // 1.4.7 predates MCP stable mappings; reuse the MCP data
                    // bundled in Forge 1.4.7's source artifact for all loaders.
                    forgeBuiltinMCP(mcp!!)
                    devNamespace("forgeMCP")
                } else if (minecraft == "1.5.2") {
                    // 1.5.2 predates MCP stable mappings; reuse the MCP data
                    // bundled in Forge 1.5.2's source artifact for all loaders.
                    forgeBuiltinMCP("7.8.1.738")
                    devNamespace("forgeMCP")
                } else if (minecraft == "1.6.4") {
                    // 1.6.4 predates mcp_stable; Forge's source archive carries
                    // the searge and MCP names used by ForgeGradle 2.
                    forgeBuiltinMCP(mcp!!)
                } else {
                    searge()
                    mcp("stable", mcp!!)
                }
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
                    val unimixins = target["unimixins"] as String?
                    if (unimixins != null) {
                        "implementation"(unimixins) { isTransitive = false }
                    } else if (minecraft == "1.6.4" || minecraft == "1.5.2") {
                        // Forge 1.5.2 and 1.6.4 predate UniMixins; bundle Mixin
                        // 0.7.11 and log4j2 (required by Mixin's logging).
                        val mixin = "org.spongepowered:mixin:0.7.11-SNAPSHOT"
                        "implementation"(mixin) {
                            exclude(module = "launchwrapper")
                            exclude(module = "guava")
                            exclude(module = "gson")
                            exclude(module = "commons-io")
                        }
                        "shadowBundle"(mixin) {
                            exclude(module = "launchwrapper")
                            exclude(module = "guava")
                            exclude(module = "gson")
                            exclude(module = "commons-io")
                        }
                        "implementation"("org.apache.logging.log4j:log4j-core:2.3.2")
                        "implementation"("org.apache.logging.log4j:log4j-api:2.3.2")
                        "shadowBundle"("org.apache.logging.log4j:log4j-core:2.3.2")
                        "shadowBundle"("org.apache.logging.log4j:log4j-api:2.3.2")
                        if (minecraft == "1.5.2") {
                            // Minecraft 1.5.2's runtime does not provide Gson or
                            // Commons IO, which Mixin needs for its config/export.
                            "implementation"("com.google.code.gson:gson:2.2.2")
                            "shadowBundle"("com.google.code.gson:gson:2.2.2")
                            "implementation"("commons-io:commons-io:2.4")
                            "shadowBundle"("commons-io:commons-io:2.4")
                        }
                    }
                }
                "ornithe" -> {
                    "compileOnly"(project(":libs:plume"))
                    val osl = target["osl"] as String
                    for (module in unimined.osl(minecraft, osl)) {
                        "modImplementation"(module)
                    }
                    // OSL core has no Minecraft-specific versions, so unimined.osl()
                    // skips it; without core the dev runtime fails mod resolution.
                    val oslCore = target["oslCore"] as String?
                    if (oslCore != null) {
                        "modImplementation"("net.ornithemc.osl:core:$oslCore")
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
                    if (minecraft == "1.6.4" || minecraft == "1.5.2") {
                        this["FMLCorePlugin"] = "dev.xhyrom.brigo.core.BrigoForgeCore"
                        this["TweakOrder"] = "-100000"
                    }
                }
            }
        }

        if (loader == "forge" && (minecraft == "1.6.4" || minecraft == "1.5.2")) {
            // FML 1.6.4/1.5.2's ASM transformers parse mixin classes before
            // Mixin runs; emit the shared mixin package as Java 7 class files.
            tasks.named<JavaCompile>("compileJava") {
                doLast {
                    val classesDir = destinationDirectory.get().asFile
                    val mixinDir = File(classesDir, "dev/xhyrom/brigo/mixin")
                    if (!mixinDir.exists()) return@doLast
                    mixinDir.walkTopDown().filter { it.isFile && it.name.endsWith(".class") }.forEach { file ->
                        val bytes = file.readBytes()
                        if (bytes.size >= 8) {
                            val major = ((bytes[6].toInt() and 0xFF) shl 8) or (bytes[7].toInt() and 0xFF)
                            if (major > 51) {
                                bytes[6] = 0
                                bytes[7] = 51
                                file.writeBytes(bytes)
                            }
                        }
                    }
                }
            }

            tasks.named<ShadowJar>("shadowJar") {
                doLast {
                    val jarFile = archiveFile.get().asFile
                    if (!jarFile.exists()) return@doLast

                    val tempFile = File(jarFile.parentFile, "${jarFile.name}.tmp")
                    ZipFile(jarFile).use { input ->
                        ZipOutputStream(FileOutputStream(tempFile)).use { output ->
                            val entries = input.entries()
                            while (entries.hasMoreElements()) {
                                val entry = entries.nextElement()
                                var bytes = input.getInputStream(entry).use { it.readBytes() }
                                if (entry.name.startsWith("dev/xhyrom/brigo/mixin/")
                                    && entry.name.endsWith(".class")
                                    && bytes.size >= 8
                                ) {
                                    val major = ((bytes[6].toInt() and 0xFF) shl 8) or (bytes[7].toInt() and 0xFF)
                                    if (major > 51) {
                                        bytes[6] = 0
                                        bytes[7] = 51
                                    }
                                }
                                if (minecraft == "1.5.2"
                                    && entry.name == "META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
                                ) {
                                    bytes = "dev.xhyrom.brigo.core.BrigoGlobalProperties\n".toByteArray()
                                }
                                val newEntry = ZipEntry(entry.name)
                                newEntry.time = entry.time
                                output.putNextEntry(newEntry)
                                output.write(bytes)
                                output.closeEntry()
                            }
                        }
                    }
                    Files.move(
                        tempFile.toPath(),
                        jarFile.toPath(),
                        StandardCopyOption.REPLACE_EXISTING
                    )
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

        if (loader == "ornithe") {
            evaluationDependsOn(":libs:plume")
            val plumeJar = project(":libs:plume").tasks.named<Jar>("jar")
            val shadowJarTask = tasks.named<ShadowJar>("shadowJar")

            shadowJarTask.configure {
                archiveFileName.set("${base.archivesName.get()}-all-shadow.jar")
            }

            // Plume is compiled against unrelocated Brigadier and merged after
            // shadow relocation so its OSL/Brigadier calls stay compatible
            // with the OSL Commands mod.
            val mergePlume = tasks.register<Zip>("mergePlume") {
                dependsOn(shadowJarTask, plumeJar)
                archiveFileName.set("${base.archivesName.get()}-all.jar")
                destinationDirectory.set(layout.buildDirectory.dir("libs"))
                from(zipTree(shadowJarTask.get().archiveFile))
                from(zipTree(plumeJar.get().archiveFile)) {
                    exclude("META-INF/MANIFEST.MF")
                }
            }

            tasks.named<RemapJarTask>("remapJar") {
                dependsOn(mergePlume)
                asJar {
                    inputFile.set(mergePlume.flatMap { it.archiveFile })
                }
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
    version = modVersion

    val curseforgeToken = providers.gradleProperty("curseforge.token")
        .orElse(providers.environmentVariable("CURSEFORGE_TOKEN"))

    val modrinthToken = providers.gradleProperty("modrinth.token")
        .orElse(providers.environmentVariable("MODRINTH_TOKEN"))

    val githubToken = providers.gradleProperty("github.token")
        .orElse(providers.environmentVariable("GITHUB_TOKEN"))
        .orElse(providers.environmentVariable("GH_TOKEN"))
        .orElse(
            providers.exec {
                commandLine("gh", "auth", "token")
                isIgnoreExitValue = true
            }.standardOutput.asText.map { it.trim() }
        )

    val cfOptions = curseforgeOptions {
        accessToken.set(curseforgeToken)
        projectId.set("1312795")
        clientRequired.set(true)
        serverRequired.set(true)
    }

    val mrOptions = modrinthOptions {
        accessToken.set(modrinthToken)
        projectId.set("aUlP5oV2")
    }

    val ghOptions = githubOptions {
        accessToken.set(githubToken)
        repository.set("xhyrom/brigo")
        commitish.set("main")
    }

    val targetJars = mutableListOf<Provider<RegularFile>>()

    for (target in brigoTargets) {
        val minecraft = target["minecraft"] as String
        val loader = target["loader"] as String
        val safeMinecraft = minecraft.replace('.', '_')
        val targetPath = ":targets:$minecraft-$loader"

        val loaderLabel = when (loader) {
            "forge" -> "Forge"
            "fabric" -> "Fabric"
            "ornithe" -> "Ornithe"
            else -> error("Unknown loader $loader for $targetPath")
        }
        val modLoaderName = when (loader) {
            "forge" -> "forge"
            "fabric" -> "legacy-fabric"
            "ornithe" -> "ornithe"
            else -> error("Unknown loader $loader for $targetPath")
        }

        val proj = project(targetPath)
        val remapJarProvider = proj.provider {
            proj.tasks.named<RemapJarTask>("remapJar")
                .flatMap { it.asJar.archiveFile }
        }.flatMap { it }
        targetJars.add(remapJarProvider)

        modrinth("modrinth${loaderLabel}_${safeMinecraft}") {
            from(mrOptions)

            file.set(remapJarProvider)
            version.set("${modVersion}+${minecraft}")
            displayName = "Brigo $loaderLabel ${modVersion}+${minecraft}"
            minecraftVersions.set(listOf(minecraft))
            modLoaders.add(modLoaderName)

            when (loader) {
                "forge" -> if (target["unimixins"] != null) requires("unimixins")
                "fabric" -> requires {
                    slug = "legacy-fabric-api"
                }
                "ornithe" -> requires {
                    slug = "osl"
                }
            }
        }

        if (loader == "forge") {
            curseforge("curseforgeForge_${safeMinecraft}") {
                from(cfOptions)

                file.set(remapJarProvider)
                version.set("${modVersion}+${minecraft}")
                displayName = "Brigo Forge ${modVersion}+${minecraft}"
                minecraftVersions.set(listOf(minecraft))
                modLoaders.add("forge")
                if (target["unimixins"] != null) requires("unimixins")
            }
        }
    }

    github("github") {
        from(ghOptions)

        file.set(targetJars.first())
        additionalFiles.from(targetJars.drop(1))
        version.set(modVersion)
        tagName.set(modVersion)
        displayName = "Brigo $modVersion"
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