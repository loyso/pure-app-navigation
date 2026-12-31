package purenav.app.gallery

import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import purenav.app.editor.EditorScreen
import purenav.app.editor.EditorViewModel
import purenav.app.transition.Visit
import purenav.app.viewer.ViewerScreen
import purenav.core.nav.Navigator
import purenav.core.nav.Route

fun EntryProviderScope<NavKey>.galleryEntries(navigator: Navigator, gridState: LazyGridState) {
    entry<Route.Grid> {
        GridScreen(vm = hiltViewModel(), gridState, onOpenViewer = navigator::openViewer, onOpenAbout = navigator::openAbout)
    }
    entry<Route.Viewer>(clazzContentKey = { ONE_VISIT }) { route ->
        Visit(onBack = navigator::back, isOnTop = navigator.isOnPhoto) {
            ViewerScreen(route, onShowPhoto = navigator::showPhoto, onPlaced = gridState::reveal, onEdit = navigator::openEditor)
        }
    }
    entry<Route.Editor> { route ->
        Visit(onBack = navigator::leaveEditor) {
            EditorScreen(vm = hiltViewModel<EditorViewModel, EditorViewModel.Factory> { it.create(route) }, onLeave = navigator::leaveEditor)
        }
    }
}

private const val ONE_VISIT = "viewer"
