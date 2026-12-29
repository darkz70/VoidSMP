plugins {
    java
    // Minecraft 26.4 uses Loom's non-remapped (official-name) setup.
    id("net.fabricmc.fabric-loom") version "1.19.7"
}

group = "me.darkz70"
version = "1.0.0"

base {
    archivesName.set("VDSLoader-Server-Fabric")
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(25))
    }
}

repositories {
    mavenCentral()
    maven("https://maven.fabricmc.net/") { name = "FabricMC" }
}

dependencies {
    minecraft("com.mojang:minecraft:26.4")
    implementation("net.fabricmc:fabric-loader:0.20.1")
    implementation("net.fabricmc.fabric-api:fabric-api:0.169.4+26.4")
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.11.4")
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
}

tasks.test {
    useJUnitPlatform()
}

tasks.processResources {
    inputs.property("version", project.version)
    filesMatching("fabric.mod.json") {
        expand(mutableMapOf("version" to project.version.toString()))
    }
}

tasks.jar {
    archiveFileName.set("${base.archivesName.get()}-${project.version}.jar")
}
