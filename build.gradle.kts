plugins {
    java
    // Версию подставляет CI (Resolve Fabric versions) под актуальный релиз loom.
    id("net.fabricmc.fabric-loom") version "0.0.0"
}

group = "me.darkz70"
version = providers.gradleProperty("mod_version").get()

base {
    archivesName.set("VoidSMP-Spectra")
}

// 26.4: клиентский код — отдельный source set (как в официальном примере FabricMC),
// иначе клиентские модули Fabric API не попадают на compile classpath.
loom {
    splitEnvironmentSourceSets()
    mods {
        create("voidspectra") {
            sourceSet(sourceSets.getByName("main"))
            sourceSet(sourceSets.getByName("client"))
        }
    }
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
    // Игра 26.x не обфусцирована: mappings не нужны, код пишется по официальным именам Mojang (mojmap).
    implementation("net.fabricmc:fabric-loader:${providers.gradleProperty("loader_version").get()}")
    implementation("net.fabricmc.fabric-api:fabric-api:${providers.gradleProperty("fabric_api_version").get()}")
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
