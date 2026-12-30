package purenav.app.viewer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import purenav.app.state.WhileOnScreen
import purenav.core.data.Access
import purenav.core.data.MediaRepository
import purenav.core.data.PermissionStatus
import purenav.core.data.photoStrip
import purenav.core.model.MediaId
import purenav.core.nav.Route

@HiltViewModel(assistedFactory = PhotoStripViewModel.Factory::class)
class PhotoStripViewModel @AssistedInject constructor(
    @Assisted opened: Route.Viewer,
    repository: MediaRepository,
    permissions: PermissionStatus,
) : ViewModel() {
    private val current = MutableStateFlow(opened.mediaId)

    private val stored = repository.all.map { all -> all.photos.map { it.id } }.distinctUntilChanged()

    val state: StateFlow<PhotoStripUiState> = combine(current, permissions.access, stored, ::stripOf)
        .stateIn(viewModelScope, WhileOnScreen, PhotoStripUiState(listOf(opened.mediaId)))

    fun onShown(photo: MediaId) {
        current.value = photo
    }

    private fun stripOf(current: MediaId, access: Access, stored: List<MediaId>): PhotoStripUiState =
        if (access == Access.NeedsPermission) {
            PhotoStripUiState(listOf(current))
        } else {
            PhotoStripUiState(photoStrip(stored, current, previous = state.value.photos), isStored = current in stored)
        }

    @AssistedFactory
    interface Factory {
        fun create(opened: Route.Viewer): PhotoStripViewModel
    }
}
