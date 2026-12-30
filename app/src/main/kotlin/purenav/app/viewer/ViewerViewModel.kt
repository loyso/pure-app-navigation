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
import kotlinx.coroutines.flow.stateIn
import purenav.app.state.WhileOnScreen
import purenav.core.data.Access
import purenav.core.data.AccessDialog
import purenav.core.data.IndexFailure
import purenav.core.data.MediaIndexer
import purenav.core.data.MediaRepository
import purenav.core.data.PermissionStatus
import purenav.core.data.PhotoLookup
import purenav.core.model.MediaData
import purenav.core.nav.Route

@HiltViewModel(assistedFactory = ViewerViewModel.Factory::class)
class ViewerViewModel @AssistedInject constructor(
    @Assisted val route: Route.Viewer,
    private val repository: MediaRepository,
    private val indexer: MediaIndexer,
    private val permissions: PermissionStatus,
) : ViewModel() {
    private val failedPicture = MutableStateFlow<MediaData?>(null)

    val state: StateFlow<ViewerUiState> = combine(permissions.access, permissions.dialog, repository.one(route.mediaId), indexer.failure, failedPicture, ::stateOf)
        .stateIn(viewModelScope, WhileOnScreen, atFirst())

    fun onResume() {
        failedPicture.value = null
        permissions.refresh()
        if (state.value in worthAnotherRead) indexer.refresh()
    }

    fun onAccessAnswer(rationaleBefore: Boolean, rationaleAfter: Boolean) {
        permissions.onAnswer(rationaleBefore, rationaleAfter)
        indexer.refresh()
    }

    fun onPictureFailed(media: MediaData) {
        failedPicture.value = media
    }

    fun onTryAgain() {
        indexer.refresh()
    }

    private fun atFirst(): ViewerUiState {
        val seen = repository.alreadySeen(route.mediaId)
        return if (seen == null || permissions.access.value == Access.NeedsPermission) ViewerUiState.Loading else ViewerUiState.Ready(seen)
    }

    private fun stateOf(access: Access, dialog: AccessDialog, lookup: PhotoLookup, failure: IndexFailure?, failedPicture: MediaData?): ViewerUiState = when {
        access == Access.NeedsPermission -> ViewerUiState.NeedsAccess(dialog)
        lookup is PhotoLookup.Found -> if (lookup.media == failedPicture) ViewerUiState.Unopenable else ViewerUiState.Ready(lookup.media)
        failure == IndexFailure.Reading -> ViewerUiState.Unreadable
        failure == IndexFailure.Storing -> ViewerUiState.Unstorable
        lookup is PhotoLookup.Missing ->
            if (access == Access.Partial || lookup.indexedWith == Access.Partial) ViewerUiState.NotAmongPicked else ViewerUiState.NotFound
        else -> ViewerUiState.Loading
    }

    private companion object {
        val worthAnotherRead = setOf(ViewerUiState.NotAmongPicked, ViewerUiState.Unreadable, ViewerUiState.Unstorable)
    }

    @AssistedFactory
    interface Factory {
        fun create(route: Route.Viewer): ViewerViewModel
    }
}
