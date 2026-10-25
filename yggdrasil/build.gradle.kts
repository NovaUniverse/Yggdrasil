plugins {
    id("com.gradleup.shadow")
}

tasks.jar {
    archiveBaseName.set("Yggdrasil")
    archiveClassifier.set("dev")
}

val nmsBundle = configurations.create("nmsBundle")

repositories {
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://nexus.novauniverse.net/repository/novauniverse-group/") {
        name = "novauniverseGroup"
    }
    mavenCentral()
}

dependencies {
    compileOnlyApi("io.papermc.paper:paper-api:${rootProject.extra["paperApiVersion"]}")
    compileOnly(project(":yggdrasil-nms-mapper"))
    nmsBundle(project(path = ":yggdrasil-nms-mapper", configuration = "runtimeElements"))
    rootProject.subprojects
        .filter { it.name.startsWith("yggdrasil-nms-v") }
        .forEach { versionModule ->
            nmsBundle(project(path = versionModule.path, configuration = "runtimeElements"))
        }
}

tasks.shadowJar {
    archiveBaseName.set("Yggdrasil")
    archiveClassifier.set("")
    configurations = listOf(nmsBundle)
}

tasks.assemble {
    dependsOn(tasks.shadowJar)
}

publishing {
    publications.named<MavenPublication>("mavenJava") {
        artifact(tasks.shadowJar) {
            builtBy(tasks.shadowJar)
        }
        artifact(tasks.sourcesJar)
    }
}






