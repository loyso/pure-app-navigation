package purenav.app.editor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun EditorScreen(vm: EditorViewModel, onLeave: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val isSaved = (state as? EditorUiState.Cropping)?.save == Save.Done
    ConsentDialogs(vm.consent)
    LaunchedEffect(isSaved) { if (isSaved) onLeave() }
    EditorContent(state, onFrameMoved = vm::onFrameMoved, onPictureFailed = vm::onPictureFailed, onCancel = onLeave, onSave = vm::onSave)
}
