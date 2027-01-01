package purenav.app.viewer

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.memory.MemoryCache
import purenav.app.R
import purenav.app.permission.AccessNeeded
import purenav.app.playback.Showing
import purenav.app.transition.FlightLayer
import purenav.app.transition.fadingInFlight
import purenav.app.transition.sharedMedia
import purenav.app.transition.viewerPhotoRequest
import purenav.app.ui.Action
import purenav.app.ui.GalleryFailed
import purenav.app.ui.Message
import purenav.app.ui.MessageWithActions
import purenav.core.model.MediaData

@Composable
fun ViewerContent(
    state: ViewerUiState,
    onRequestAccess: () -> Unit,
    onOpenSettings: () -> Unit,
    onTryAgain: () -> Unit,
    onPictureFailed: (MediaData) -> Unit,
    flies: Boolean = true,
    steps: PhotoSteps? = null,
    showingOf: @Composable (MediaData) -> Showing? = { null },
    onSwitchSound: () -> Unit = {},
) {
    when (state) {
        ViewerUiState.Loading -> Message(stringResource(R.string.loading_photo), Modifier.photoSteps(steps))
        ViewerUiState.Unopenable -> Message(stringResource(R.string.photo_unopenable), Modifier.photoSteps(steps))
        ViewerUiState.NotFound -> Message(stringResource(R.string.photo_not_found), Modifier.photoSteps(steps))
        ViewerUiState.NotAmongPicked ->
            MessageWithActions(stringResource(R.string.photo_not_among_picked), Modifier.photoSteps(steps)) { Action(stringResource(R.string.pick_more), onRequestAccess) }
        is ViewerUiState.Failed -> GalleryFailed(state.failure, onTryAgain, Modifier.photoSteps(steps))
        is ViewerUiState.NeedsAccess -> AccessNeeded(stringResource(R.string.access_for_photo), state.dialog, onRequestAccess, onOpenSettings)
        is ViewerUiState.Ready -> {
            if (state.media.isVideo) Video(state.media, showingOf(state.media), flies, steps, onSwitchSound) else Photo(state.media, flies, steps, onPictureFailed)
        }
    }
}

@Composable
private fun Photo(photo: MediaData, flies: Boolean, steps: PhotoSteps?, onFailed: (MediaData) -> Unit) {
    val description = stringResource(R.string.photo_with_dimensions, photo.id.value, photo.width, photo.height)
    Picture(photo, description, Modifier.fitted(photo).flying(photo, flies).photoSteps(steps), onFailed = { onFailed(photo) })
}

@Composable
private fun Video(video: MediaData, showing: Showing?, flies: Boolean, steps: PhotoSteps?, onSwitchSound: () -> Unit) {
    val description = stringResource(R.string.video_with_dimensions, video.id.value, video.width, video.height)
    val player = showing?.player
    val lastFrame = showing?.lastFrame
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fitted(video).flying(video, flies)) {
            Picture(video, description.takeIf { player == null }, Modifier.fillMaxSize().photoSteps(steps.takeIf { player == null }))
            lastFrame?.let { LastFrame(it, if (flies && !showing.goesOnElsewhere) Modifier.fadingInFlight() else Modifier) }
        }
        if (player != null) {
            VideoPlayer(player, onSwitchSound, Modifier.semantics { contentDescription = description }.photoSteps(steps)) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    Picture(video, description = null, Modifier.fitted(video))
                    lastFrame?.let { LastFrame(it, Modifier.fitted(video)) }
                }
            }
        }
    }
}

@Composable
private fun LastFrame(frame: ImageBitmap, modifier: Modifier) = Image(frame, contentDescription = null, modifier.fillMaxSize(), contentScale = ContentScale.Crop)

@Composable
private fun Modifier.flying(media: MediaData, flies: Boolean) = if (flies) sharedMedia(media.id, FlightLayer.Photo) else this

private fun Modifier.fitted(media: MediaData) = fillMaxSize().wrapContentSize().aspectRatio(media.aspectRatio)

@Composable
private fun Picture(media: MediaData, description: String?, modifier: Modifier, onFailed: () -> Unit = {}) {
    val context = LocalPlatformContext.current
    var lastSeen by remember(media.id) { mutableStateOf<MemoryCache.Key?>(null) }
    AsyncImage(
        model = remember(media) { lastSeen?.let { viewerPhotoRequest(context, media.contentUri, until = it) } ?: viewerPhotoRequest(context, media.contentUri) },
        contentDescription = description,
        onSuccess = { lastSeen = it.result.memoryCacheKey },
        onError = { onFailed() },
        contentScale = ContentScale.Crop,
        modifier = modifier,
    )
}
