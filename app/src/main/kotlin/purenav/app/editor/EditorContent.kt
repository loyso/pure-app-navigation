package purenav.app.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import purenav.app.insets.insideSafeArea
import purenav.app.transition.FlightLayer
import purenav.app.transition.abovePhotos
import purenav.app.transition.sharedMedia
import purenav.app.transition.viewerPhotoRequest
import purenav.app.ui.Message
import purenav.app.ui.MessageText
import purenav.app.ui.Spacing
import purenav.core.model.CropFrame
import purenav.core.model.PhotoTransitionKey
import purenav.core.model.PhotoTransitionRole

@Composable
fun EditorContent(state: EditorUiState, onFrameMoved: (CropFrame) -> Unit, onPictureFailed: () -> Unit, onCancel: () -> Unit, onSave: () -> Unit) {
    Column(Modifier.fillMaxSize().insideSafeArea()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (state) {
                EditorUiState.Loading -> Message("Loading photo")
                EditorUiState.Unopenable -> Message("Couldn't open this photo")
                EditorUiState.NotFound -> Message("This photo is no longer in your gallery")
                is EditorUiState.Cropping -> CropArea(state, onFrameMoved, onPictureFailed)
            }
        }
        val cropping = state as? EditorUiState.Cropping
        if (cropping?.save == Save.Failed) MessageText("Couldn't save the photo. Your storage may be full", Modifier.fillMaxWidth().padding(horizontal = Spacing.screenMargin))
        Buttons(canSave = cropping?.canSave == true, isSaving = cropping?.save == Save.Running, onCancel, onSave)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Buttons(canSave: Boolean, isSaving: Boolean, onCancel: () -> Unit, onSave: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().abovePhotos().padding(Spacing.screenMargin),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onCancel, ButtonDefaults.shapes()) { Text("Cancel") }
        if (isSaving) LoadingIndicator(Modifier.semantics { contentDescription = "Saving" })
        Button(onSave, ButtonDefaults.shapes(), enabled = canSave) { Text("Save") }
    }
}

@Composable
private fun CropArea(state: EditorUiState.Cropping, onFrameMoved: (CropFrame) -> Unit, onPictureFailed: () -> Unit) {
    val draft = state.draft
    val kept = state.frame.inPixels(draft.width, draft.height)
    val context = LocalPlatformContext.current
    var picture by remember { mutableStateOf(Rect.Zero) }
    Box(Modifier.fillMaxSize()) {
        AsyncImage(
            model = remember(draft.contentUri) { viewerPhotoRequest(context, draft.contentUri) },
            contentDescription = "Photo ${draft.photo.value} to crop",
            onError = { onPictureFailed() },
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(clearOfTheBackSwipe())
                .wrapContentSize()
                .aspectRatio(draft.aspectRatio)
                .onPlaced { picture = checkNotNull(it.parentLayoutCoordinates).localBoundingBoxOf(it) }
                .sharedMedia(PhotoTransitionKey(draft.photo, PhotoTransitionRole.Image), FlightLayer.Photo),
        )
        CropFrameLayer(
            frame = state.frame,
            picture = { picture },
            size = "${kept.width} × ${kept.height}",
            canMove = state.canMove,
            onFrameMoved = onFrameMoved,
            modifier = Modifier.matchParentSize().abovePhotos(),
        )
    }
}

@Composable
private fun clearOfTheBackSwipe(): WindowInsets =
    WindowInsets.systemGestures.only(WindowInsetsSides.Horizontal)
        .union(WindowInsets(Spacing.screenMargin, Spacing.screenMargin, Spacing.screenMargin, Spacing.screenMargin))
