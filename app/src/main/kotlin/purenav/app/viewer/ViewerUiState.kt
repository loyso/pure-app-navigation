package purenav.app.viewer

import purenav.core.data.AccessDialog
import purenav.core.data.IndexFailure
import purenav.core.model.MediaData

sealed interface ViewerUiState {
    data object Loading : ViewerUiState

    data class Ready(val media: MediaData) : ViewerUiState

    data object Unopenable : ViewerUiState

    data object VideoUnopenable : ViewerUiState

    data object NotFound : ViewerUiState

    data object NotAmongPicked : ViewerUiState

    data class Failed(val failure: IndexFailure) : ViewerUiState

    data class NeedsAccess(val dialog: AccessDialog) : ViewerUiState
}
