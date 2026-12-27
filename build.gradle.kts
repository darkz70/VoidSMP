plugins {
    java
}

group = "me.darkz70"
    version = "1.10.25"

java {
    toolchain {
        // Paper 26.2 собран на Java 25 — целимся туда же
        languageVersion.set(JavaLanguageVersion.of(25))
    }
}

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    // Paper 26.2 публикует API с версией "26.2.build.<N>-stable"
    // (актуальный N смотри на https://fill.papermc.io або в панели хостинга)
    compileOnly("io.papermc.paper:paper-api:26.2.build.129-stable")
    // Item 19: мягкая зависимость для BossDisguise (маскировка типа моба-носителя
    // в F3 "Targeted Entity"). Только compileOnly — на сервере должен стоять свой
    // ProtocolLib.jar (plugin.yml: softdepend), в наш jar он не зашивается.
    compileOnly("net.dmulloy2:ProtocolLib:5.4.0")
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
}

tasks.processResources {
    // Подставляем версию проекта в plugin.yml
    filesMatching("plugin.yml") {
        expand("version" to project.version.toString())
    }
}

tasks.jar {
    archiveFileName.set("${rootProject.name}-${project.version}.jar")
}
