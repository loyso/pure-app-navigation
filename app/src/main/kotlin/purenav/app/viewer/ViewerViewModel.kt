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
import purenav.core.data.Gallery
import purenav.core.data.GalleryStatus
import purenav.core.data.MediaRepository
import purenav.core.data.PhotoLookup
import purenav.core.model.MediaData
import purenav.core.nav.Route

@HiltViewModel(assistedFactory = ViewerViewModel.Factory::class)
class ViewerViewModel @AssistedInject constructor(
    @Assisted val route: Route.Viewer,
    private val repository: MediaRepository,
    private val gallery: Gallery,
) : ViewModel() {
    private val failedPicture = MutableStateFlow<MediaData?>(null)

    val state: StateFlow<ViewerUiState> = combine(gallery.status, repository.one(route.mediaId), failedPicture, ::stateOf)
        .stateIn(viewModelScope, WhileOnScreen, atFirst())

    fun onResume() {
        failedPicture.value = null
        gallery.checkAccess()
        if (state.value is ViewerUiState.Failed || state.value == ViewerUiState.NotAmongPicked) gallery.readAgain()
    }

    fun onAccessAnswer(rationaleBefore: Boolean, rationaleAfter: Boolean) = gallery.onAccessAnswer(rationaleBefore, rationaleAfter)

    fun onPictureFailed(media: MediaData) {
        failedPicture.value = media
    }

    fun onTryAgain() = gallery.readAgain()

    private fun atFirst(): ViewerUiState {
        val seen = repository.alreadySeen(route.mediaId)
        return if (seen == null || gallery.current.access == Access.NeedsPermission) ViewerUiState.Loading else ViewerUiState.Ready(seen)
    }

    private fun stateOf(status: GalleryStatus, lookup: PhotoLookup, failedPicture: MediaData?): ViewerUiState = when {
        status.access == Access.NeedsPermission -> ViewerUiState.NeedsAccess(status.dialog)
        lookup is PhotoLookup.Found -> if (lookup.media == failedPicture) unopenable(lookup.media) else ViewerUiState.Ready(lookup.media)
        lookup is PhotoLookup.Missing && status.failure == null ->
            if (status.access == Access.Partial || lookup.indexedWith == Access.Partial) ViewerUiState.NotAmongPicked else ViewerUiState.NotFound
        else -> status.failure?.let(ViewerUiState::Failed) ?: ViewerUiState.Loading
    }

    private fun unopenable(media: MediaData) = if (media.isVideo) ViewerUiState.VideoUnopenable else ViewerUiState.Unopenable

    @AssistedFactory
    interface Factory {
        fun create(route: Route.Viewer): ViewerViewModel
    }
}
