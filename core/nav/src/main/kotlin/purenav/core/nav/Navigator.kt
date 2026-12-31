package purenav.core.nav

import purenav.core.model.MediaId

class Navigator(private val stack: RouteStack) {
    val isOnPhoto: Boolean get() = stack.routes.last() is Route.Viewer

    fun openViewer(mediaId: MediaId) {
        val viewer = Route.Viewer(mediaId)
        if (stack.routes.last() != viewer) stack.push(viewer)
    }

    fun openAbout() {
        if (stack.routes.last() == Route.Grid) stack.push(Route.About)
    }

    fun openEditor(mediaId: MediaId) {
        if (stack.routes.last() == Route.Viewer(mediaId)) stack.push(Route.Editor(mediaId))
    }

    fun leaveEditor() {
        if (stack.routes.last() is Route.Editor) stack.pop()
    }

    fun back(): Boolean = stack.pop()

    fun openDeepLink(url: String, testLinks: Boolean = false): Boolean {
        val routes = parseRoute(url, testLinks) ?: return false
        stack.replaceAll(routes)
        return true
    }

    fun showPhoto(mediaId: MediaId) {
        val top = stack.routes.last()
        val viewer = Route.Viewer(mediaId)
        if (top is Route.Viewer && top != viewer) stack.replaceTop(viewer)
    }
}
