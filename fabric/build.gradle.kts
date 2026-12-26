import xyz.wagyourtail.unimined.api.minecraft.task.RemapJarTask

plugins {
    idea
    id("xyz.wagyourtail.unimined")
    id("com.github.johnrengelman.shadow")
}

val modId: String = property("mod_id") as String
val minecraftVersion: String = property("minecraft_version") as String
val mcpVersion: String = property("mcp_version") as String
val loaderVersion: String = property("fabric_loader_version") as String

val shadowBundle: Configuration by configurations.creating

// Apple Silicon JNA compatibility
if (
    System.getProperty("os.name").startsWith("Mac") &&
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

unimined.minecraft {
    version(minecraftVersion)

    legacyFabric {
        loader(loaderVersion)
    }

    mappings {
        searge()
        mcp("stable", mcpVersion)
    }

    defaultRemapJar = true
}

repositories {
   unimined.legacyFabricMaven()
}

dependencies {
    implementation(project(":common", configuration = "noRemap"))
    shadowBundle(project(":common", configuration = "noRemap"))
}

tasks.named<RemapJarTask>("remapJar") {
    dependsOn(tasks.shadowJar)
    asJar {
        inputFile.set(tasks.shadowJar.get().archiveFile)
        archiveFileName = "${base.archivesName.get()}.jar"
    }
}

tasks.build {
    dependsOn(tasks.named("remapJar"))
}

// Apple Silicon compatibility
if (
    System.getProperty("os.name").startsWith("Mac") &&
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
