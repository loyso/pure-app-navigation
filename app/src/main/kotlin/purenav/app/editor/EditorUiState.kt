package purenav.app.editor

import purenav.core.data.EditDraft
import purenav.core.model.CropFrame

sealed interface EditorUiState {
    data object Loading : EditorUiState
    data class Cropping(val draft: EditDraft, val frame: CropFrame) : EditorUiState
    data object Unopenable : EditorUiState
    data object NotFound : EditorUiState
}
