plugins {
    id("io.papermc.paperweight.userdev")
}

paperweight.reobfArtifactConfiguration = io.papermc.paperweight.userdev.ReobfArtifactConfiguration.MOJANG_PRODUCTION

repositories {
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://nexus.novauniverse.net/repository/novauniverse-group/") {
        name = "novauniverseGroup"
    }
    mavenCentral()
}

dependencies {
    paperweight.paperDevBundle(rootProject.extra["paperApiVersion"].toString())
    compileOnly(project(":yggdrasil-nms-mapper"))
}

