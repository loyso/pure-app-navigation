package purenav.app

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import purenav.app.about.aboutEntry
import purenav.app.gallery.galleryEntries
import purenav.app.insets.LocalSafeArea
import purenav.app.insets.windowSafeArea
import purenav.app.transition.LocalSharedTransitionScope
import purenav.app.transition.flight
import purenav.app.ui.PureTheme
import purenav.app.ui.WindowFollows
import purenav.core.model.Language
import purenav.core.model.ThemeChoice
import purenav.core.nav.NavBackStackAdapter
import purenav.core.nav.Navigator
import purenav.core.nav.Route

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun App(
    theme: ThemeChoice,
    onChooseTheme: (ThemeChoice) -> Unit,
    onChooseLanguage: (Language) -> Unit,
    startRoutes: List<Route> = listOf(Route.Grid),
    links: Flow<String> = emptyFlow(),
    testLinks: Boolean = false,
    onRoutes: suspend (List<Route>) -> Unit = {},
) {
    val backStack = rememberNavBackStack(*startRoutes.toTypedArray())
    val navigator = remember(backStack) { Navigator(NavBackStackAdapter(backStack)) }
    val gridState = rememberLazyGridState()
    val latestTheme by rememberUpdatedState(theme)
    LaunchedEffect(navigator, links, testLinks) {
        links.collect { navigator.openDeepLink(it, testLinks) }
    }
    LaunchedEffect(backStack, onRoutes) {
        snapshotFlow { backStack.filterIsInstance<Route>() }.collect(onRoutes)
    }
    PureTheme(theme) {
        WindowFollows(theme)
        val motion = MaterialTheme.motionScheme
        SharedTransitionLayout {
            CompositionLocalProvider(LocalSharedTransitionScope provides this, LocalSafeArea provides windowSafeArea()) {
                NavDisplay(
                    backStack = backStack,
                    onBack = { navigator.back() },
                    entryDecorators = listOf(
                        rememberSaveableStateHolderNavEntryDecorator(),
                        rememberViewModelStoreNavEntryDecorator(),
                    ),
                    transitionSpec = { motion.flight() },
                    popTransitionSpec = { motion.flight() },
                    predictivePopTransitionSpec = { motion.flight() },
                    entryProvider = entryProvider {
                        galleryEntries(navigator, gridState, { latestTheme }, onChooseTheme, onChooseLanguage)
                        aboutEntry(navigator)
                    },
                )
            }
        }
    }
}
