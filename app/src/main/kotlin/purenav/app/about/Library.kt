package purenav.app.about

import androidx.annotation.StringRes
import purenav.app.R

data class Library(val name: String, val license: License)

enum class License(@get:StringRes val title: Int, val url: String) {
    Apache2(R.string.license_apache_2, "https://www.apache.org/licenses/LICENSE-2.0"),
    Mit(R.string.license_mit, "https://opensource.org/license/mit"),
    PublicDomain(R.string.license_public_domain, "https://sqlite.org/copyright.html"),
}

val libraries = listOf(
    Library("Accompanist", License.Apache2),
    Library("Android Jetpack", License.Apache2),
    Library("Checker Framework", License.Mit),
    Library("Coil", License.Apache2),
    Library("Compose Multiplatform", License.Apache2),
    Library("Dagger and Hilt", License.Apache2),
    Library("Error Prone", License.Apache2),
    Library("Guava", License.Apache2),
    Library("J2ObjC", License.Apache2),
    Library("Jakarta and javax.inject", License.Apache2),
    Library("JSpecify", License.Apache2),
    Library("JSR 305", License.Apache2),
    Library("Kotlin", License.Apache2),
    Library("kotlinx libraries", License.Apache2),
    Library("Material icons", License.Apache2),
    Library("Okio", License.Apache2),
    Library("SQLite", License.PublicDomain),
)
