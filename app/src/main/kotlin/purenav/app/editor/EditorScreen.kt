package purenav.app.editor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun EditorScreen(vm: EditorViewModel, onCancel: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    EditorContent(state, onFrameMoved = vm::onFrameMoved, onPictureFailed = vm::onPictureFailed, onCancel = onCancel)
}
