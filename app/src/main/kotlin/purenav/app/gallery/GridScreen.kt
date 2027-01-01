package purenav.app.gallery

import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import purenav.app.permission.AskForVideosOnce
import purenav.app.permission.rememberAccessRequest
import purenav.app.transition.isAtRest
import purenav.core.model.MediaId

@Composable
fun GridScreen(vm: GridViewModel, gridState: LazyGridState, onOpenViewer: (MediaId) -> Unit, onOpenAbout: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val autoplay = hiltViewModel<AutoplayViewModel>()
    val items = (state.photos as? GridPhotos.Ready)?.items.orEmpty()
    val request = rememberAccessRequest(vm::onAccessAnswer)
    LifecycleResumeEffect(vm) {
        vm.onResume()
        onPauseOrDispose {}
    }
    AskForVideosOnce(state.access, request.ask)
    GridContent(
        state = state,
        onRequestAccess = request.ask,
        onOpenSettings = request.openSettings,
        onTryAgain = vm::onTryAgain,
        onOpenViewer = onOpenViewer,
        gridState = gridState,
        onChooseSize = vm::onChooseSize,
        onChooseTheme = vm::onChooseTheme,
        onChooseAutoplay = vm::onChooseAutoplay,
        onChooseLanguage = vm::onChooseLanguage,
        onOpenAbout = onOpenAbout,
        playback = autoplay.playbackIn(gridState, items, isAtRest()),
    )
}
