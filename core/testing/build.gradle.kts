plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    api(project(":core:nav"))
    api(project(":core:data"))
    implementation(libs.sqlite)
    testImplementation(kotlin("test"))
    testImplementation(libs.kotlinx.coroutines.test)
}
