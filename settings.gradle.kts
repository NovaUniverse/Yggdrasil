pluginManagement {
    repositories {
        gradlePluginPortal()
        maven("https://repo.papermc.io/repository/maven-public/")
    }
    plugins {
        id("io.papermc.paperweight.userdev") version "2.0.0-beta.24"
        id("com.gradleup.shadow") version "9.6.1"
    }
}

rootProject.name = "Yggdrasil"
include(
    ":yggdrasil",
    ":yggdrasil-game-engine",
    ":yggdrasil-game-engine-testkit",
    ":yggdrasil-nms-mapper",
    ":yggdrasil-nms-v26_3"
)


