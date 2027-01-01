package purenav.app.gallery

import android.view.ViewGroup
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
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
    val view = LocalView.current as ViewGroup
    var isResizing by remember { mutableStateOf(false) }
    fun beforeTheFlight() = autoplay.keepFrame(view::copyPlayingVideo)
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
        onOpenViewer = {
            beforeTheFlight()
            onOpenViewer(it)
        },
        gridState = gridState,
        onChooseSize = {
            beforeTheFlight()
            vm.onChooseSize(it)
        },
        onChooseTheme = vm::onChooseTheme,
        onChooseAutoplay = vm::onChooseAutoplay,
        onChooseLanguage = vm::onChooseLanguage,
        onOpenAbout = {
            beforeTheFlight()
            onOpenAbout()
        },
        showing = autoplay.playbackIn(gridState, items, isAtRest() && !isResizing),
        onFlying = { isResizing = it },
        onSwitchSound = autoplay::onSwitchSound,
    )
}
