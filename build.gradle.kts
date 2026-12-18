plugins {
    base
    alias(libs.plugins.kotlin.jvm) apply false
    id("xyz.jpenilla.run-paper") version "3.0.2" apply false
    id("de.eldoria.plugin-yml.paper") version "0.9.0" apply false
}

group = "net.ririfa"
version = "2.1.5"

subprojects {
    group = rootProject.group
    version = rootProject.version

    repositories {
        mavenCentral()
        maven("https://repo.papermc.io/repository/maven-public/")
        maven("https://repo.ririfa.net/releases/") {
            content { includeGroup("net.ririfa") }
        }
    }
}

tasks.build {
    dependsOn(":legacy:build", ":modern:build")
}
