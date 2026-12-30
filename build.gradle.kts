plugins {
    java
    // Версию подставляет CI (Resolve Fabric versions) под актуальный релиз loom.
    id("fabric-loom") version "0.0.0"
}

loom {
    // Официальные маппинги Mojang: Yarn для 26.x не публикуется, код — на mojmap-именах.
    officialMojangMappings()
}

group = "me.darkz70"
version = providers.gradleProperty("mod_version").get()

base {
    archivesName.set("VoidSMP-Spectra")
}

java {
    // Minecraft 26.x собирается на JDK 25.
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(25))
    }
}

repositories {
    mavenCentral()
    maven("https://maven.fabricmc.net/") { name = "FabricMC" }
}

dependencies {
    minecraft("com.mojang:minecraft:${providers.gradleProperty("minecraft_version").get()}")
    // С 26.x игра больше не обфусцирована, а Yarn не публикуется:
    // код пишется по официальным именам Mojang (mojmap), mappings не нужны.
    modImplementation("net.fabricmc:fabric-loader:${providers.gradleProperty("loader_version").get()}")
    modImplementation("net.fabricmc.fabric-api:fabric-api:${providers.gradleProperty("fabric_api_version").get()}")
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
