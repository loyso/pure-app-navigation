package purenav.app.editor

import purenav.core.data.EditDraft
import purenav.core.model.CropFrame

sealed interface EditorUiState {
    data object Loading : EditorUiState
    data class Cropping(val draft: EditDraft, val frame: CropFrame, val save: Save = Save.NotStarted) : EditorUiState {
        val canMove: Boolean get() = save == Save.NotStarted || save == Save.Failed
        val canSave: Boolean get() = canMove && frame != CropFrame.WholePhoto
    }
    data object Unopenable : EditorUiState
    data object NotFound : EditorUiState
}

enum class Save { NotStarted, Running, Failed, Done }
