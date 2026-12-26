plugins {
    `java-library`
}

repositories {
    mavenCentral()
}

dependencies {
    api("com.mojang:brigadier:1.0.18")
    api("me.lucko:commodore-file:1.0")
    api("org.tinylog:tinylog-api:2.7.0")

    compileOnly("com.google.guava:guava:32.1.3-jre")
    testImplementation("com.google.guava:guava:32.1.3-jre")

    testImplementation("org.junit.jupiter:junit-jupiter:5.10.2")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
}
