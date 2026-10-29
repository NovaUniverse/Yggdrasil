tasks.jar {
    archiveBaseName.set("GameEngineTestKit")
}

repositories {
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://nexus.novauniverse.net/repository/novauniverse-group/") {
        name = "novauniverseGroup"
    }
    mavenCentral()
}

dependencies {
    compileOnlyApi("io.papermc.paper:paper-api:${rootProject.extra["paperApiVersion"]}")
    compileOnlyApi(project(":yggdrasil"))
    compileOnlyApi(project(":yggdrasil-game-engine"))
}

