import groovy.json.JsonSlurper
import org.gradle.api.plugins.ExtraPropertiesExtension

pluginManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
        maven("https://oss.sonatype.org/content/repositories/snapshots")
        maven("https://maven.architectury.dev/")
        maven("https://maven.fabricmc.net/")
        maven("https://maven.legacyfabric.net/")
        maven("https://maven.minecraftforge.net/")
        maven("https://repo.spongepowered.org/maven/")
        maven("https://maven.wagyourtail.xyz/releases")
        maven("https://maven.wagyourtail.xyz/snapshots")
        maven("https://maven.ornithemc.net/releases")
        maven("https://maven.ornithemc.net/snapshots")
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "brigo"

@Suppress("UNCHECKED_CAST")
val brigoTargets = JsonSlurper().parse(file("gradle/targets.json")) as List<Map<String, Any?>>
gradle.extensions.getByType(ExtraPropertiesExtension::class.java).set("brigoTargets", brigoTargets)

sequenceOf(
    ":libs:glyph",
    ":libs:relay",
    ":libs:lattice"
).forEach {
    include(it)
}

for (target in brigoTargets) {
    val minecraft = target["minecraft"] as String
    val loader = target["loader"] as String
    val projectPath = ":targets:$minecraft-$loader"
    include(projectPath)
    project(projectPath).projectDir = file("versions/$minecraft/$loader")
}

// Legacy modules stay included until the 1.12.2 migration is complete.
sequenceOf(
    "common",
    "fabric",
    "forge",
    "ornithe"
).forEach {
    include(":$it")
}
