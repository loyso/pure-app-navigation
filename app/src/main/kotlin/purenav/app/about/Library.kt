package purenav.app.about

data class Library(val name: String, val license: License)

enum class License(val title: String, val url: String) {
    Apache2("Apache License 2.0", "https://www.apache.org/licenses/LICENSE-2.0"),
    PublicDomain("Public domain", "https://sqlite.org/copyright.html"),
}

val libraries = listOf(
    Library("Accompanist", License.Apache2),
    Library("Android Jetpack", License.Apache2),
    Library("Coil", License.Apache2),
    Library("Compose Multiplatform", License.Apache2),
    Library("Dagger and Hilt", License.Apache2),
    Library("Guava", License.Apache2),
    Library("Jakarta and javax.inject", License.Apache2),
    Library("JSpecify", License.Apache2),
    Library("JSR 305", License.Apache2),
    Library("Kotlin", License.Apache2),
    Library("kotlinx libraries", License.Apache2),
    Library("Material icons", License.Apache2),
    Library("Okio", License.Apache2),
    Library("SQLite", License.PublicDomain),
)
