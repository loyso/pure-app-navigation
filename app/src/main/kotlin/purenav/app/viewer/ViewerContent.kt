package purenav.app.viewer

import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.memory.MemoryCache
import purenav.app.R
import purenav.app.permission.AccessNeeded
import purenav.app.transition.FlightLayer
import purenav.app.transition.sharedMedia
import purenav.app.transition.viewerPhotoRequest
import purenav.app.ui.Action
import purenav.app.ui.Message
import purenav.app.ui.MessageWithActions
import purenav.core.model.MediaData
import purenav.core.model.PhotoTransitionKey
import purenav.core.model.PhotoTransitionRole

@Composable
fun ViewerContent(
    state: ViewerUiState,
    onRequestAccess: () -> Unit,
    onOpenSettings: () -> Unit,
    onTryAgain: () -> Unit,
    onPictureFailed: (MediaData) -> Unit,
    flies: Boolean = true,
    steps: PhotoSteps? = null,
) {
    when (state) {
        ViewerUiState.Loading -> Message(stringResource(R.string.loading_photo), Modifier.photoSteps(steps))
        ViewerUiState.Unopenable -> Message(stringResource(R.string.photo_unopenable), Modifier.photoSteps(steps))
        ViewerUiState.NotFound -> Message(stringResource(R.string.photo_not_found), Modifier.photoSteps(steps))
        ViewerUiState.NotAmongPicked ->
            MessageWithActions(stringResource(R.string.photo_not_among_picked), Modifier.photoSteps(steps)) { Action(stringResource(R.string.pick_more), onRequestAccess) }
        ViewerUiState.Unreadable -> MessageWithActions(stringResource(R.string.gallery_unreadable), Modifier.photoSteps(steps)) { Action(stringResource(R.string.try_again), onTryAgain) }
        ViewerUiState.Unstorable -> MessageWithActions(stringResource(R.string.gallery_unstorable), Modifier.photoSteps(steps)) { Action(stringResource(R.string.try_again), onTryAgain) }
        is ViewerUiState.NeedsAccess -> AccessNeeded(stringResource(R.string.access_for_photo), state.dialog, onRequestAccess, onOpenSettings)
        is ViewerUiState.Ready -> {
            val context = LocalPlatformContext.current
            var lastSeen by remember(state.media.id) { mutableStateOf<MemoryCache.Key?>(null) }
            AsyncImage(
                model = remember(state.media) { lastSeen?.let { viewerPhotoRequest(context, state.media.contentUri, until = it) } ?: viewerPhotoRequest(context, state.media.contentUri) },
                contentDescription = stringResource(R.string.photo_with_dimensions, state.media.id.value, state.media.width, state.media.height),
                onSuccess = { lastSeen = it.result.memoryCacheKey },
                onError = { onPictureFailed(state.media) },
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .wrapContentSize()
                    .aspectRatio(state.media.aspectRatio)
                    .then(if (flies) Modifier.sharedMedia(PhotoTransitionKey(state.media.id, PhotoTransitionRole.Image), FlightLayer.Photo) else Modifier)
                    .photoSteps(steps),
            )
        }
    }
}
