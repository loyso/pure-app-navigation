package purenav.app.gallery

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import purenav.app.editor.EditorScreen
import purenav.app.editor.EditorViewModel
import purenav.app.transition.isArriving
import purenav.app.transition.isLeaving
import purenav.app.transition.touchableWhile
import purenav.app.viewer.ViewerScreen
import purenav.core.model.Language
import purenav.core.model.ThemeChoice
import purenav.core.nav.Navigator
import purenav.core.nav.Route

fun EntryProviderScope<NavKey>.galleryEntries(
    navigator: Navigator,
    gridState: LazyGridState,
    theme: () -> ThemeChoice,
    onChooseTheme: (ThemeChoice) -> Unit,
    onChooseLanguage: (Language) -> Unit,
) {
    entry<Route.Grid> {
        GridScreen(
            vm = hiltViewModel(),
            gridState = gridState,
            onOpenViewer = navigator::openViewer,
            theme = theme(),
            onChooseTheme = onChooseTheme,
            onChooseLanguage = onChooseLanguage,
            onOpenAbout = navigator::openAbout,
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

private const val ONE_VISIT = "viewer"
