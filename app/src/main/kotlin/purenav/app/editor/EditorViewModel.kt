package purenav.app.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import purenav.core.data.ContinuationStore
import purenav.core.data.EditDraft
import purenav.core.data.MediaRepository
import purenav.core.data.PhotoLookup
import purenav.core.model.CropFrame
import purenav.core.model.EditOperation
import purenav.core.model.MediaData
import purenav.core.nav.Route

@HiltViewModel(assistedFactory = EditorViewModel.Factory::class)
class EditorViewModel @AssistedInject constructor(
    @Assisted private val route: Route.Editor,
    private val continuations: ContinuationStore,
    private val repository: MediaRepository,
) : ViewModel() {
    private val current = MutableStateFlow(repository.alreadySeen(route.mediaId)?.let { cropping(newDraft(it)) } ?: EditorUiState.Loading)
    val state: StateFlow<EditorUiState> = current.asStateFlow()

    private val movedFrames = Channel<CropFrame>(Channel.CONFLATED)

    init {
        viewModelScope.launch {
            val draft = continuations.find(route.mediaId) ?: begin()
            current.value = draft?.let(::cropping) ?: EditorUiState.NotFound
            for (frame in movedFrames) continuations.change(route.mediaId, EditOperation.Crop(frame))
        }
    }

    fun onFrameMoved(frame: CropFrame) {
        current.update { state -> if (state is EditorUiState.Cropping) state.copy(frame = frame) else state }
        movedFrames.trySend(frame)
    }

    fun onPictureFailed() {
        current.value = EditorUiState.Unopenable
    }

    private suspend fun begin(): EditDraft? {
        val lookup = repository.one(route.mediaId).first { it !is PhotoLookup.WaitingForIndex }
        return (lookup as? PhotoLookup.Found)?.let { newDraft(it.media) }?.also { continuations.begin(it) }
    }

    private fun newDraft(photo: MediaData) =
        EditDraft(route.mediaId, photo.contentUri, photo.width, photo.height, EditOperation.Crop(CropFrame.WholePhoto))

    private fun cropping(draft: EditDraft): EditorUiState = when (val operation = draft.operation) {
        is EditOperation.Crop -> EditorUiState.Cropping(draft, operation.frame)
    }

    @AssistedFactory
    interface Factory {
        fun create(route: Route.Editor): EditorViewModel
    }
}
