plugins {
    java
    // 26.4 uses Loom's non-remapped (official-name) setup, as Fabric API does.
    id("net.fabricmc.fabric-loom") version "1.19.7"
}

group = "me.darkz70"
version = "1.0.0"

base {
    archivesName.set("VoidLoader-Fabric")
}

java {
    toolchain {
        // Minecraft 26.4 / Fabric Loom 1.19.x require JDK 25.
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
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
}

tasks.processResources {
    inputs.property("version", project.version)
    filesMatching("fabric.mod.json") {
        expand(mutableMapOf("version" to project.version.toString()))
    }
}

// The zip is hosted by the server. The client reads it into memory and never
// writes it to resourcepacks/, mods/, or a cache directory.
val packageContent = tasks.register<Zip>("packageContent") {
    group = "build"
    archiveFileName.set("voidloader-content-${project.version}.zip")
    destinationDirectory.set(layout.buildDirectory.dir("distributables"))
    from(layout.projectDirectory.dir("content")) {
        exclude("manifest.example.json")
    }
}

tasks.assemble {
    dependsOn(packageContent)
}

tasks.jar {
    archiveFileName.set("${base.archivesName.get()}-${project.version}.jar")
}
