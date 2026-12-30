package purenav.app.gallery

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch
import purenav.app.state.WhileOnScreen
import purenav.core.data.Access
import purenav.core.data.AccessDialog
import purenav.core.data.IndexFailure
import purenav.core.data.MediaIndexer
import purenav.core.data.MediaRepository
import purenav.core.data.PermissionStatus
import purenav.core.data.StoredPhotos
import purenav.core.data.ThumbnailSizeSetting
import purenav.core.model.ThumbnailSize

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class GridViewModel @Inject constructor(
    repository: MediaRepository,
    private val indexer: MediaIndexer,
    private val permissions: PermissionStatus,
    private val thumbnailSize: ThumbnailSizeSetting,
) : ViewModel() {
    val state: StateFlow<GridUiState> =
        combine(
            permissions.access,
            permissions.dialog,
            repository.all.onStart { if (isStarting()) emit(NOTHING_STORED) },
            indexer.failure,
            thumbnailSize.size,
            ::stateOf,
        )
            .distinctUntilChanged()
            .transformLatest { next ->
                if (next.photos == GridPhotos.Loading) delay(QUICK_READ_MS)
                emit(next)
            }
            .stateIn(viewModelScope, WhileOnScreen, GridUiState(permissions.access.value, GridPhotos.Starting, permissions.dialog.value))

    fun onResume() {
        permissions.refresh()
        indexer.refresh()
    }

    fun onAccessAnswer(rationaleBefore: Boolean, rationaleAfter: Boolean) {
        permissions.onAnswer(rationaleBefore, rationaleAfter)
        indexer.refresh()
    }

    fun onTryAgain() {
        indexer.refresh()
    }

    fun onChooseSize(size: ThumbnailSize) {
        viewModelScope.launch { thumbnailSize.choose(size) }
    }

    private fun isStarting() = state.value.photos == GridPhotos.Starting

    private fun stateOf(access: Access, dialog: AccessDialog, stored: StoredPhotos, failure: IndexFailure?, size: ThumbnailSize) = GridUiState(
        access,
        when {
            access == Access.NeedsPermission -> GridPhotos.Ready(emptyList())
            stored.photos.isNotEmpty() || stored.indexedWith == access -> GridPhotos.Ready(stored.photos)
            failure == IndexFailure.Reading -> GridPhotos.Unreadable
            failure == IndexFailure.Storing -> GridPhotos.Unstorable
            else -> GridPhotos.Loading
        },
        dialog,
        size,
    )

    private companion object {
        const val QUICK_READ_MS = 300L
        val NOTHING_STORED = StoredPhotos(emptyList(), indexedWith = null)
    }
}
