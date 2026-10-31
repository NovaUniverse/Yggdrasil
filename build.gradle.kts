plugins {
    base
    id("maven-publish")
}

group = "net.novauniverse.yggdrasil"
version = "1.0.0-SNAPSHOT"
extra["paperApiVersion"] = "26.3.build.223-stable"

allprojects {
    group = rootProject.group
    version = rootProject.version
}

subprojects {
    apply(plugin = "java-library")
    apply(plugin = "maven-publish")

    extensions.configure<JavaPluginExtension> {
        toolchain.languageVersion.set(JavaLanguageVersion.of(25))
        withSourcesJar()
    }

    tasks.withType<JavaCompile>().configureEach {
        options.encoding = "UTF-8"
        options.release.set(25)
    }

    if (project.name in setOf("yggdrasil", "yggdrasil-game-engine")) {
        extensions.configure<PublishingExtension> {
            publications {
                create<MavenPublication>("mavenJava") {
                    if (project.name == "yggdrasil-game-engine") {
                        from(components["java"])
                    }
                    artifactId = if (project.name == "yggdrasil") "Yggdrasil" else "YggdrasilGameEngine"

                    pom.withXml {
                        val pomNode = asNode()
                        val existingDependencies = pomNode.get("dependencies") as? groovy.util.NodeList
                        existingDependencies?.forEach { pomNode.remove(it as groovy.util.Node) }

                        val dependenciesNode = pomNode.appendNode("dependencies")
                        fun addProvidedDependency(dependencyGroup: String, dependencyArtifact: String, dependencyVersion: String) {
                            val dependencyNode = dependenciesNode.appendNode("dependency")
                            dependencyNode.appendNode("groupId", dependencyGroup)
                            dependencyNode.appendNode("artifactId", dependencyArtifact)
                            dependencyNode.appendNode("version", dependencyVersion)
                            dependencyNode.appendNode("scope", "provided")
                        }

                        addProvidedDependency(
                            "io.papermc.paper",
                            "paper-api",
                            rootProject.extra["paperApiVersion"].toString()
                        )
                        if (project.name == "yggdrasil-game-engine") {
                            addProvidedDependency(
                                "net.novauniverse.yggdrasil",
                                "Yggdrasil",
                                project.version.toString()
                            )
                        }
                    }
                }
            }
            repositories {
                maven {
                    name = "novauniverse"
                    url = uri("https://nexus.novauniverse.net/repository/novauniverse/")
                    credentials(PasswordCredentials::class)
                }
            }
        }
    }
}

publishing {
    publications {
        create<MavenPublication>("parentPom") {
            groupId = rootProject.group.toString()
            artifactId = "Yggdrasil-parent"
            version = rootProject.version.toString()
            pom {
                packaging = "pom"
            }
        }
    }
    repositories {
        maven {
            name = "novauniverse"
            url = uri("https://nexus.novauniverse.net/repository/novauniverse/")
            credentials(PasswordCredentials::class)
        }
    }
}

tasks.register("deploy") {
    group = "publishing"
    description = "Publishes the parent POM and all plugin modules to NovaUniverse Nexus."
    dependsOn("publish")
    dependsOn(":yggdrasil:publish", ":yggdrasil-game-engine:publish")
}





