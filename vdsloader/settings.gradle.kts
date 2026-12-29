pluginManagement {
    repositories {
        maven("https://maven.fabricmc.net/") { name = "FabricMC" }
        gradlePluginPortal()
        mavenCentral()
    }
}

rootProject.name = "VDSLoader"

include("server")
include("client")
