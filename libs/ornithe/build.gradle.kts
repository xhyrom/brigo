plugins {
    `java-library`
}

repositories {
    mavenCentral()
    maven("https://maven.ornithemc.net/releases")
}

dependencies {
    compileOnly(project(":libs:lattice"))
    compileOnly("com.mojang:brigadier:1.3.11")
    compileOnly("net.ornithemc.osl-gen2:commands:0.2.2+mc14w28a-mc1.12.2")

    testImplementation(project(":libs:lattice"))
    testImplementation("com.mojang:brigadier:1.3.11")
    testImplementation("org.junit.jupiter:junit-jupiter:5.10.2")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
}
