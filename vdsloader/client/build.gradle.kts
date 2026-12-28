import java.nio.ByteBuffer
import java.security.SecureRandom
import java.util.HexFormat
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

plugins {
    java
    // Minecraft 26.4 uses Loom's non-remapped (official-name) setup.
    id("net.fabricmc.fabric-loom") version "1.19.7"
}

group = "me.darkz70"
version = "1.0.0"

base {
    archivesName.set("VDSLoader-Client-Fabric")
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
}

val assetSourceDir = file("src/main/resources/assets")
val keyFile = file("src/main/resources/vdsloader/encryption.key")
val encryptedAssetsDir = layout.buildDirectory.dir("encrypted-assets")

/** Must use the same format as EncryptedResources.decrypt. */
fun encryptAsset(plaintext: ByteArray, key: ByteArray): ByteArray {
    val iv = ByteArray(12)
    SecureRandom().nextBytes(iv)
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
    val ciphertext = cipher.doFinal(plaintext)
    val magic = "VDSENC01".toByteArray(Charsets.US_ASCII)
    return ByteBuffer.allocate(magic.size + iv.size + ciphertext.size)
        .put(magic)
        .put(iv)
        .put(ciphertext)
        .array()
}

val encryptAssets = tasks.register("encryptAssets") {
    group = "build"
    description = "Encrypts client assets into the resources packaged in the mod JAR."
    inputs.files(fileTree(assetSourceDir))
    inputs.file(keyFile)
    outputs.dir(encryptedAssetsDir)

    doLast {
        val key = HexFormat.of().parseHex(keyFile.readText().trim())
        require(key.size == 32) { "VDSLoader key must contain 32 bytes" }

        val outputRoot = encryptedAssetsDir.get().asFile
        outputRoot.deleteRecursively()
        assetSourceDir.walkTopDown().filter { it.isFile }.forEach { source ->
            val relative = source.relativeTo(assetSourceDir).invariantSeparatorsPath
            val normalized = "assets/$relative"
            val target = outputRoot.resolve(normalized)
            target.parentFile.mkdirs()

            val bytes = source.readBytes()
            // Fabric reads language files and the mod icon directly from the
            // mod container, bypassing ModNioPackResources.
            val plaintext = normalized.contains("/lang/") || normalized.endsWith("/icon.png")
            target.writeBytes(if (plaintext) bytes else encryptAsset(bytes, key))
        }
    }
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
}

tasks.processResources {
    dependsOn(encryptAssets)
    // Original assets are replaced by the encrypted copies added to the JAR.
    exclude("assets/**")
    inputs.property("version", project.version)
    filesMatching("fabric.mod.json") {
        expand(mutableMapOf("version" to project.version.toString()))
    }
}

tasks.jar {
    dependsOn(encryptAssets)
    from(encryptedAssetsDir)
    archiveFileName.set("${base.archivesName.get()}-${project.version}.jar")
}
