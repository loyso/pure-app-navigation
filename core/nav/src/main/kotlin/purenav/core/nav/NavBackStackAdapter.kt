package purenav.core.nav

import androidx.compose.runtime.snapshots.Snapshot
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey

class NavBackStackAdapter(private val backStack: NavBackStack<NavKey>) : RouteStack {
    override val routes: List<Route> get() = backStack.filterIsInstance<Route>()

    override fun push(route: Route) {
        backStack.add(route)
    }

    override fun pop(): Boolean {
        if (backStack.size <= 1) return false
        backStack.removeAt(backStack.lastIndex)
        return true
    }

    override fun replaceTop(route: Route) {
        backStack[backStack.lastIndex] = route
    }

    override fun replaceAll(routes: List<Route>) {
        require(routes.isNotEmpty())
        Snapshot.withMutableSnapshot {
            backStack.clear()
            backStack.addAll(routes)
        }
    }
}
