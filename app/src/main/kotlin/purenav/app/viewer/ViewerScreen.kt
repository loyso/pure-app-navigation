package purenav.app.viewer

import android.os.Build
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.Transition
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.rememberViewModelStoreOwner
import androidx.media3.common.Player
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import purenav.app.insets.insideSafeArea
import purenav.app.permission.rememberAccessRequest
import purenav.app.transition.abovePhotos
import purenav.app.ui.Spacing
import purenav.core.model.MediaData
import purenav.core.model.MediaId
import purenav.core.nav.Route

@Composable
fun ViewerScreen(route: Route.Viewer, onShowPhoto: (MediaId) -> Unit, onPlaced: (Int) -> Unit, onEdit: (MediaId) -> Unit) {
    val strip = hiltViewModel<PhotoStripViewModel, PhotoStripViewModel.Factory> { it.create(route) }
    val playback = hiltViewModel<PlaybackViewModel>()
    val state by strip.state.collectAsStateWithLifecycle()
    val photos = state.photos
    LaunchedEffect(strip, route) { strip.onShown(route.mediaId) }
    val atRest = isAtRest()
    var hasArrived by remember { mutableStateOf(false) }
    val index = if (photos.size > 1) photos.indexOf(route.mediaId) else -1
    LaunchedEffect(index, atRest) {
        if (atRest) hasArrived = true
        if (atRest && index >= 0) onPlaced(index)
    }
    Box(Modifier.fillMaxSize()) {
        PhotoPager(
            pages = if (route.mediaId in photos) photos else listOf(route.mediaId),
            current = route.mediaId,
            neighbours = if (hasArrived) 1 else 0,
            canSwipe = atRest,
            playback = playback,
            onShowPhoto = onShowPhoto,
        )
        val shown = state.shown?.takeIf { it.id == route.mediaId && !it.isVideo && canWriteEdits() }
        if (shown != null) {
            EditBar(
                photo = shown,
                actions = EditActions(edit = { onEdit(shown.id) }, undo = strip::onUndo, redo = strip::onRedo),
                modifier = Modifier.align(Alignment.BottomEnd).insideSafeArea().abovePhotos().padding(Spacing.screenMargin),
            )
        }
    }
}

private fun canWriteEdits() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

@Composable
private fun PhotoPager(pages: List<MediaId>, current: MediaId, neighbours: Int, canSwipe: Boolean, playback: PlaybackViewModel, onShowPhoto: (MediaId) -> Unit) {
    val currentPage = pages.indexOf(current)
    val pager = rememberPagerState(initialPage = currentPage) { pages.size }
    DisposableEffect(pager, pages, current) {
        if (pager.currentPage != currentPage) pager.requestScrollToPage(currentPage)
        onDispose {}
    }
    val latestPages by rememberUpdatedState(pages)
    val latestOnShowPhoto by rememberUpdatedState(onShowPhoto)
    LaunchedEffect(pager) {
        snapshotFlow { pager.isScrollInProgress }
            .drop(1)
            .filter { scrolling -> !scrolling }
            .collect { latestPages.getOrNull(pager.currentPage)?.let(latestOnShowPhoto) }
    }
    HorizontalPager(pager, beyondViewportPageCount = neighbours, userScrollEnabled = canSwipe, key = { pages[it].value }) { page ->
        val steps = remember(pages, page) { if (pages.size > 1) PhotoSteps(pages, page) { latestOnShowPhoto(it) } else null }
        PhotoPage(Route.Viewer(pages[page]), isCurrent = pages[page] == current, steps, playback::onSwitchSound) { playback.playerOf(it, isCurrent = pages[page] == current, isAtRest = canSwipe) }
    }
}

@Composable
private fun PhotoPage(photo: Route.Viewer, isCurrent: Boolean, steps: PhotoSteps?, onSwitchSound: () -> Unit, playerOf: @Composable (MediaData) -> Player?) {
    key(photo.mediaId) {
        CompositionLocalProvider(LocalViewModelStoreOwner provides rememberViewModelStoreOwner()) {
            Photo(vm = hiltViewModel<ViewerViewModel, ViewerViewModel.Factory> { it.create(photo) }, isCurrent, steps, onSwitchSound, playerOf)
        }
    }
}

@Composable
private fun isAtRest(): Boolean {
    val screen = LocalNavAnimatedContentScope.current.transition
    val display = generateSequence<Transition<*>>(screen) { it.parentTransition }.last()
    return screen.targetState == EnterExitState.Visible && (screen.currentState == EnterExitState.Visible || display.currentState == display.targetState)
}

@Composable
private fun Photo(vm: ViewerViewModel, isCurrent: Boolean, steps: PhotoSteps?, onSwitchSound: () -> Unit, playerOf: @Composable (MediaData) -> Player?) {
    val state by vm.state.collectAsStateWithLifecycle()
    val request = rememberAccessRequest(vm::onAccessAnswer)
    LifecycleResumeEffect(vm) {
        vm.onResume()
        onPauseOrDispose {}
    }
    ViewerContent(
        state = state,
        flies = isCurrent,
        steps = steps,
        playerOf = playerOf,
        onSwitchSound = onSwitchSound,
        onRequestAccess = request.ask,
        onOpenSettings = request.openSettings,
        onTryAgain = vm::onTryAgain,
        onPictureFailed = vm::onPictureFailed,
    )
}
