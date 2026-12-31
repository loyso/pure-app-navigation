package purenav.core.nav

import purenav.core.model.MediaId
import java.net.URI
import java.net.URISyntaxException

fun parseRoute(url: String, testLinks: Boolean = false): List<Route>? {
    val uri = try {
        URI(url)
    } catch (_: URISyntaxException) {
        return null
    }
    val path = when {
        uri.scheme == "https" && uri.host == "pureapp.example" -> uri.path.orEmpty()
        testLinks && uri.scheme == "pureapp-test" && uri.host != null -> "/${uri.host}${uri.path.orEmpty()}"
        else -> return null
    }.removePrefix("/")
    if (path.isEmpty()) return listOf(Route.Grid)
    if (path == "about") return listOf(Route.Grid, Route.About)
    val segments = path.split('/')
    if (segments.size != 2 || segments[0] != "photo") return null
    val id = segments[1].toLongOrNull() ?: return null
    return listOf(Route.Grid, Route.Viewer(MediaId(id)))
}
