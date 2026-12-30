plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room3)
}

kotlin {
    jvmToolchain(21)
}

room3 {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    api(project(":core:model"))
    implementation(libs.room3.runtime)
    ksp(libs.room3.compiler)
    testImplementation(kotlin("test"))
    testImplementation(libs.room3.testing)
    testImplementation(libs.sqlite.bundled)
}
