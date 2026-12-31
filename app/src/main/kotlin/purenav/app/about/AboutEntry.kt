package purenav.app.about

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import purenav.app.transition.isArriving
import purenav.app.transition.isLeaving
import purenav.app.transition.touchableWhile
import purenav.core.nav.Navigator
import purenav.core.nav.Route

fun EntryProviderScope<NavKey>.aboutEntry(navigator: Navigator) {
    entry<Route.About> {
        BackHandler(enabled = isArriving(), onBack = navigator::back)
        Box(Modifier.touchableWhile(!isLeaving())) {
            AboutScreen(onBack = navigator::back)
        }
    }
}
