package purenav.app.editor

import purenav.core.data.EditDraft
import purenav.core.model.canTurn

sealed interface EditorUiState {
    data object Loading : EditorUiState
    data class Editing(val draft: EditDraft, val save: Save = Save.NotStarted) : EditorUiState {
        val canChange: Boolean get() = save == Save.NotStarted || save == Save.Failed
        val canRotate: Boolean get() = canChange && draft.operation.canTurn
        val canSave: Boolean get() = canChange && !draft.operation.changesNothing
    }
    data object Unopenable : EditorUiState
    data object NotFound : EditorUiState
}

enum class Save { NotStarted, Running, Failed, Done }
