plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    api(project(":core:model"))
    api(libs.navigation3.runtime)
    implementation(libs.kotlinx.serialization.core)
    testImplementation(kotlin("test"))
    testImplementation(project(":core:testing"))
    testImplementation(libs.kotlinx.serialization.json)
}
