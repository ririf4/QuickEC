import net.minecrell.pluginyml.bukkit.BukkitPluginDescription
import net.minecrell.pluginyml.paper.PaperPluginDescription
import org.gradle.api.artifacts.component.ProjectComponentIdentifier

plugins {
    alias(libs.plugins.kotlin.jvm)
    id("xyz.jpenilla.run-paper")
    id("de.eldoria.plugin-yml.paper")
}

dependencies {
    compileOnly(libs.paper.modern)
    implementation(project(":common"))

    library(libs.kotlin.stdlib)
    library(libs.kotlin.reflect)
    library(libs.langman.core)
    library(libs.langman.yaml)
}

kotlin {
    jvmToolchain(25)
}

paper {
    name = "QuickEC"
    main = "net.ririfa.quickec.QuickEC"
    foliaSupported = false
    apiVersion = "26.1"
    load = BukkitPluginDescription.PluginLoadOrder.STARTUP
    generateLibrariesJson = true
    authors = listOf("RiriFa")
    contributors = listOf("RiriFa", "cotrin_d8")
    loader = "net.ririfa.quickec.QuickECLibraryLoader"

    serverDependencies {
        register("LuckPerms") {
            required = false
            load = PaperPluginDescription.RelativeLoadOrder.BEFORE
        }
    }

    permissions {
        register("quickec.admin") {
            description = "Allows changing QuickEC settings"
            default = BukkitPluginDescription.Permission.Default.OP
        }

        register("quickec.open.self") {
            description = "Allows the player to open their own ender chest"
            default = BukkitPluginDescription.Permission.Default.TRUE
        }

        register("quickec.open.others") {
            description = "Allows the player to open other players' ender chests"
            default = BukkitPluginDescription.Permission.Default.OP
        }

        register("quickec.open.ignore_inventory") {
            description = "Allows the player to open their ender chest even if they don't have one in their inventory"
            default = BukkitPluginDescription.Permission.Default.OP
        }

        register("quickec.open.click") {
            description = "Allows the player to open their ender chest by clicking"
            default = BukkitPluginDescription.Permission.Default.TRUE
        }
    }
}

tasks {
    jar {
        archiveBaseName = "QuickEC-modern"
        val projectJars = configurations.runtimeClasspath.get().incoming.artifactView {
            componentFilter { it is ProjectComponentIdentifier }
        }.files
        from(projectJars.elements.map { files -> files.map { zipTree(it.asFile) } }) {
            exclude("META-INF/MANIFEST.MF")
        }
    }

    runServer {
        minecraftVersion("26.3")
    }

    generatePaperPluginDescription {
        useDefaultCentralProxy()
    }
}
