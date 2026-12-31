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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import purenav.app.R
import purenav.app.insets.insideSafeArea
import purenav.app.transition.FlightLayer
import purenav.app.transition.abovePhotos
import purenav.app.transition.sharedMedia
import purenav.app.transition.viewerPhotoRequest
import purenav.app.ui.Message
import purenav.app.ui.MessageText
import purenav.app.ui.Spacing
import purenav.core.model.CropFrame
import purenav.core.model.EditOperation
import purenav.core.model.PhotoTransitionKey
import purenav.core.model.PhotoTransitionRole

@Composable
fun EditorContent(state: EditorUiState, onFrameMoved: (CropFrame) -> Unit, onRotate: () -> Unit, onPictureFailed: () -> Unit, onCancel: () -> Unit, onSave: () -> Unit) {
    Column(Modifier.fillMaxSize().insideSafeArea()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (state) {
                EditorUiState.Loading -> Message(stringResource(R.string.loading_photo))
                EditorUiState.Unopenable -> Message(stringResource(R.string.photo_unopenable))
                EditorUiState.NotFound -> Message(stringResource(R.string.photo_not_found))
                is EditorUiState.Editing -> EditArea(state, onFrameMoved, onPictureFailed)
            }
        }
        val editing = state as? EditorUiState.Editing
        if (editing?.save == Save.Failed) MessageText(stringResource(R.string.save_failed), Modifier.fillMaxWidth().padding(horizontal = Spacing.screenMargin))
        Buttons(editing, onCancel, onRotate, onSave)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Buttons(editing: EditorUiState.Editing?, onCancel: () -> Unit, onRotate: () -> Unit, onSave: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().abovePhotos().padding(Spacing.screenMargin),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onCancel, ButtonDefaults.shapes()) { Text(stringResource(R.string.cancel)) }
        if (editing?.save == Save.Running) {
            val saving = stringResource(R.string.saving)
            LoadingIndicator(Modifier.semantics { contentDescription = saving })
        } else {
            IconButton(onRotate, IconButtonDefaults.shapes(), enabled = editing?.canRotate == true) { Icon(painterResource(R.drawable.rotate), stringResource(R.string.rotate)) }
        }
        Button(onSave, ButtonDefaults.shapes(), enabled = editing?.canSave == true) { Text(stringResource(R.string.save)) }
    }
}

@Composable
private fun EditArea(state: EditorUiState.Editing, onFrameMoved: (CropFrame) -> Unit, onPictureFailed: () -> Unit) {
    val draft = state.draft
    val turn = (draft.operation as? EditOperation.Rotate)?.turn
    val context = LocalPlatformContext.current
    var picture by remember { mutableStateOf(Rect.Zero) }
    Box(Modifier.fillMaxSize()) {
        AsyncImage(
            model = remember(draft.contentUri) { viewerPhotoRequest(context, draft.contentUri) },
            contentDescription = if (turn == null) stringResource(R.string.photo_to_crop, draft.photo.value) else stringResource(R.string.photo_rotated, draft.photo.value, turn.degrees),
            onError = { onPictureFailed() },
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(clearOfTheBackSwipe())
                .wrapContentSize()
                .aspectRatio(if (turn?.swapsSides == true) 1 / draft.aspectRatio else draft.aspectRatio)
                .onPlaced { picture = checkNotNull(it.parentLayoutCoordinates).localBoundingBoxOf(it) }
                .sharedMedia(PhotoTransitionKey(draft.photo, PhotoTransitionRole.Image), FlightLayer.Photo)
                .turned(turn),
        )
        val frame = (draft.operation as? EditOperation.Crop)?.frame ?: return@Box
        val kept = frame.inPixels(draft.width, draft.height)
        CropFrameLayer(
            frame = frame,
            picture = { picture },
            size = stringResource(R.string.crop_dimensions, kept.width, kept.height),
            canMove = state.canChange,
            onFrameMoved = onFrameMoved,
            modifier = Modifier.matchParentSize().abovePhotos(),
        )
    }
}

@Composable
private fun clearOfTheBackSwipe(): WindowInsets =
    WindowInsets.systemGestures.only(WindowInsetsSides.Horizontal)
        .union(WindowInsets(Spacing.screenMargin, Spacing.screenMargin, Spacing.screenMargin, Spacing.screenMargin))
