package purenav.app.about

import kotlin.test.Test
import kotlin.test.assertEquals

class LibrariesTest {
    private val shipped = checkNotNull(System.getProperty("shipped.groups")).split(',')

    @Test
    fun everyLibraryInTheReleaseIsOnThePageAndNothingElse() {
        assertEquals(libraries.map { it.name }.toSet(), shipped.map(::nameOf).toSet() + "Material icons" + "SQLite")
    }

    private fun nameOf(group: String): String = when {
        group.startsWith("androidx.") -> "Android Jetpack"
        group.startsWith("org.jetbrains.androidx.") || group.startsWith("org.jetbrains.compose.") -> "Compose Multiplatform"
        else -> names[group] ?: group
    }

    private val names = mapOf(
        "com.google.accompanist" to "Accompanist",
        "com.google.code.findbugs" to "JSR 305",
        "com.google.dagger" to "Dagger and Hilt",
        "com.google.errorprone" to "Error Prone",
        "com.google.guava" to "Guava",
        "com.google.j2objc" to "J2ObjC",
        "com.squareup.okio" to "Okio",
        "io.coil-kt.coil3" to "Coil",
        "jakarta.inject" to "Jakarta and javax.inject",
        "javax.inject" to "Jakarta and javax.inject",
        "org.checkerframework" to "Checker Framework",
        "org.jetbrains" to "Kotlin",
        "org.jetbrains.kotlin" to "Kotlin",
        "org.jetbrains.kotlinx" to "kotlinx libraries",
        "org.jspecify" to "JSpecify",
    )
}
