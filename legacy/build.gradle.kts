plugins {
    alias(libs.plugins.kotlin.jvm)
}

dependencies {
    compileOnly(libs.paper.legacy)
    implementation(project(":common"))
}

kotlin {
    jvmToolchain(17)
}

tasks.processResources {
    val pluginVersion = project.version.toString()
    inputs.property("pluginVersion", pluginVersion)
    filesMatching("plugin.yml") {
        expand("version" to pluginVersion)
    }
}

tasks.jar {
    archiveBaseName = "QuickEC-legacy"
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    manifest.attributes["Multi-Release"] = true

    // Older servers cannot download LangMan from its custom repository.
    from(configurations.runtimeClasspath.get().elements.map { files -> files.map { zipTree(it.asFile) } }) {
        exclude("META-INF/MANIFEST.MF", "module-info.class", "META-INF/versions/**/module-info.class")
    }
}
