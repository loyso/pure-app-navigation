package purenav.app.gallery

import purenav.core.data.Access
import purenav.core.data.AccessDialog
import purenav.core.data.IndexFailure
import purenav.core.model.MediaData
import purenav.core.model.ThemeChoice
import purenav.core.model.ThumbnailSize

data class GridUiState(
    val access: Access,
    val photos: GridPhotos,
    val dialog: AccessDialog = AccessDialog.Expected,
    val size: ThumbnailSize = ThumbnailSize.Small,
    val theme: ThemeChoice = ThemeChoice.System,
    val autoplay: Boolean = true,
)

sealed interface GridPhotos {
    data object Starting : GridPhotos
    data object Loading : GridPhotos
    data class Failed(val failure: IndexFailure) : GridPhotos
    data class Ready(val items: List<MediaData>) : GridPhotos
}
