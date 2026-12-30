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
import kotlinx.coroutines.launch
import purenav.app.state.WhileOnScreen
import purenav.core.data.Access
import purenav.core.data.EditHistory
import purenav.core.data.MediaRepository
import purenav.core.data.PermissionStatus
import purenav.core.data.photoStrip
import purenav.core.model.MediaData
import purenav.core.model.MediaId
import purenav.core.nav.Route

@HiltViewModel(assistedFactory = PhotoStripViewModel.Factory::class)
class PhotoStripViewModel @AssistedInject constructor(
    @Assisted opened: Route.Viewer,
    repository: MediaRepository,
    permissions: PermissionStatus,
    private val history: EditHistory,
) : ViewModel() {
    private val current = MutableStateFlow(opened.mediaId)

    private val stored = repository.all.map { it.photos }.distinctUntilChanged()

    val state: StateFlow<PhotoStripUiState> = combine(current, permissions.access, stored, ::stripOf)
        .stateIn(viewModelScope, WhileOnScreen, PhotoStripUiState(listOf(opened.mediaId)))

    fun onShown(photo: MediaId) {
        current.value = photo
    }

    fun onUndo() {
        viewModelScope.launch { history.undo(current.value) }
    }

    fun onRedo() {
        viewModelScope.launch { history.redo(current.value) }
    }

    private fun stripOf(current: MediaId, access: Access, stored: List<MediaData>): PhotoStripUiState =
        if (access == Access.NeedsPermission) {
            PhotoStripUiState(listOf(current))
        } else {
            PhotoStripUiState(photoStrip(stored.map { it.id }, current, previous = state.value.photos), shown = stored.find { it.id == current })
        }

    @AssistedFactory
    interface Factory {
        fun create(opened: Route.Viewer): PhotoStripViewModel
    }
}
