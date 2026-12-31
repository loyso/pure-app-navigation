package purenav.app.gallery

import androidx.activity.compose.BackHandler
import androidx.compose.animation.EnterExitState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import purenav.app.editor.EditorScreen
import purenav.app.editor.EditorViewModel
import purenav.app.transition.touchableWhile
import purenav.app.viewer.ViewerScreen
import purenav.core.model.ThemeChoice
import purenav.core.nav.Navigator
import purenav.core.nav.Route

fun EntryProviderScope<NavKey>.galleryEntries(
    navigator: Navigator,
    gridState: LazyGridState,
    theme: () -> ThemeChoice,
    onChooseTheme: (ThemeChoice) -> Unit,
) {
    entry<Route.Grid> {
        GridScreen(
            vm = hiltViewModel(),
            gridState = gridState,
            onOpenViewer = navigator::openViewer,
            theme = theme(),
            onChooseTheme = onChooseTheme,
        )
    }
    entry<Route.Viewer>(clazzContentKey = { ONE_VISIT }) { route ->
        BackHandler(enabled = navigator.isOnPhoto && isArriving(), onBack = navigator::back)
        Box(Modifier.touchableWhile(navigator.isOnPhoto || !isLeaving())) {
            ViewerScreen(route, onShowPhoto = navigator::showPhoto, onPlaced = gridState::reveal, onEdit = navigator::openEditor)
        }
    }
    entry<Route.Editor> { route ->
        BackHandler(enabled = isArriving(), onBack = navigator::leaveEditor)
        Box(Modifier.touchableWhile(!isLeaving())) {
            EditorScreen(vm = hiltViewModel<EditorViewModel, EditorViewModel.Factory> { it.create(route) }, onLeave = navigator::leaveEditor)
        }
    }
}

@Composable
private fun isLeaving(): Boolean = LocalNavAnimatedContentScope.current.transition.targetState == EnterExitState.PostExit

@Composable
private fun isArriving(): Boolean = LocalNavAnimatedContentScope.current.transition.run {
    currentState == EnterExitState.PreEnter && targetState == EnterExitState.Visible
}

private const val ONE_VISIT = "viewer"
