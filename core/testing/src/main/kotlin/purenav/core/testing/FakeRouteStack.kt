package purenav.core.testing

import purenav.core.nav.Route
import purenav.core.nav.RouteStack

class FakeRouteStack(initial: List<Route> = listOf(Route.Grid)) : RouteStack {
    private val stack = initial.toMutableList()

    init {
        require(stack.isNotEmpty()) { "A back stack is never empty" }
    }

    override val routes: List<Route> get() = stack.toList()

    override fun push(route: Route) {
        stack.add(route)
    }

    override fun pop(): Boolean =
        if (stack.size > 1) {
            stack.removeAt(stack.lastIndex)
            true
        } else {
            false
        }

    override fun replaceTop(route: Route) {
        stack[stack.lastIndex] = route
    }

    override fun replaceAll(routes: List<Route>) {
        require(routes.isNotEmpty()) { "A back stack is never empty" }
        stack.clear()
        stack.addAll(routes)
    }
}
