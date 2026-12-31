package purenav.app.about

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import purenav.app.transition.Visit
import purenav.core.nav.Navigator
import purenav.core.nav.Route

fun EntryProviderScope<NavKey>.aboutEntry(navigator: Navigator) {
    entry<Route.About> {
        Visit(onBack = navigator::back) {
            AboutScreen(onBack = navigator::back)
        }
    }
}
