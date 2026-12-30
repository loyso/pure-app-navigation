package purenav.core.nav

interface RouteStack {
    val routes: List<Route>

    fun push(route: Route)

    fun pop(): Boolean

    fun replaceTop(route: Route)

    fun replaceAll(routes: List<Route>)
}
