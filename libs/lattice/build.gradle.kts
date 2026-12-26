plugins {
    `java-library`
}

repositories {
    mavenCentral()
}

dependencies {
    api(project(":libs:glyph"))
    api(project(":libs:relay"))

    // glyph's argument type registry uses Guava, which stays compileOnly there
    // (Minecraft provides it at runtime); tests still need it on the classpath.
    testImplementation("com.google.guava:guava:32.1.3-jre")

    testImplementation("org.junit.jupiter:junit-jupiter:5.10.2")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
}
