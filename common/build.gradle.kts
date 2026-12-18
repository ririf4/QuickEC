plugins {
    alias(libs.plugins.kotlin.jvm)
}

dependencies {
    compileOnly(libs.paper.legacy)
    implementation(libs.langman.core)
    implementation(libs.langman.yaml)
    runtimeOnly(libs.kotlin.reflect)
}

kotlin {
    jvmToolchain(17)
}
