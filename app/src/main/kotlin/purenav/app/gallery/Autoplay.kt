package purenav.app.gallery

import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import purenav.app.playback.Showing
import purenav.core.data.VideoInSight
import purenav.core.data.keeps
import purenav.core.data.nextToPlay
import purenav.core.model.MediaData

@Composable
fun AutoplayViewModel.playbackIn(gridState: LazyGridState, items: List<MediaData>, isAtRest: Boolean): Showing? {
    val activity = LocalActivity.current as ComponentActivity
    val isOn by isOn.collectAsStateWithLifecycle()
    val latest by rememberUpdatedState(items)
    LifecycleStartEffect(this, lifecycleOwner = activity) {
        onStopOrDispose { if (!activity.isChangingConfigurations) leave() }
    }
    LaunchedEffect(this, gridState, isOn, isAtRest) {
        when {
            !isOn -> stop()
            !isAtRest -> {
                hold()
                takeOver { contentUri -> latest.any { it.contentUri == contentUri } }
            }
            else -> activity.repeatOnLifecycle(Lifecycle.State.STARTED) {
                giveAllAChance()
                resume()
                followTheGrid(gridState) { latest }
            }
        }
    }
    return playing?.run { Showing(contentUri, player.takeIf { isOn && isAtRest }, lastFrame) }
}

private suspend fun AutoplayViewModel.followTheGrid(gridState: LazyGridState, items: () -> List<MediaData>) = coroutineScope {
    fun playingVideo() = playing?.let { playing -> items().find { it.contentUri == playing.contentUri } }
    fun videosInSight() = gridState.videosInSight(items().filterNot { it.contentUri in unplayable })
    launch {
        snapshotFlow { playing != null && playingVideo() == null }.collect { isGone -> if (isGone) stop() }
    }
    launch {
        snapshotFlow { playingVideo()?.let { !videosInSight().keeps(it.id) } == true }.collectLatest { isOutOfSight ->
            if (isOutOfSight) {
                delay(timeToComeBack)
                stop()
            }
        }
    }
    launch {
        snapshotFlow {
            val isFree = playing == null || hasEnded
            if (isFree && !gridState.isScrollInProgress) videosInSight().nextToPlay(after = playingVideo()?.id, interrupted = items().find { it.contentUri == interrupted }?.id) else null
        }.filterNotNull().collect { next -> items().find { it.id == next }?.let { play(it.contentUri) } }
    }
}

private fun LazyGridState.videosInSight(items: List<MediaData>): List<VideoInSight> {
    val videos = items.filter { it.isVideo }.associateBy { it.id.value }
    val bottom = layoutInfo.viewportEndOffset - layoutInfo.afterContentPadding
    return layoutInfo.visibleItemsInfo.mapNotNull { cell ->
        val video = videos[cell.key] ?: return@mapNotNull null
        val seen = minOf(cell.offset.y + cell.size.height, bottom) - maxOf(cell.offset.y, 0)
        VideoInSight(video.id, visible = seen.toFloat() / minOf(cell.size.height, bottom))
    }
}

private val timeToComeBack = 1.seconds
