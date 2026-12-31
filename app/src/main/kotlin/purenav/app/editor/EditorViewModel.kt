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
import purenav.core.data.EditSaver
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
    private val saver: EditSaver,
) : ViewModel() {
    private val current = MutableStateFlow(repository.alreadySeen(route.mediaId)?.let { cropping(newDraft(it)) } ?: EditorUiState.Loading)
    val state: StateFlow<EditorUiState> = current.asStateFlow()

    val consent = Consent()

    private val movedFrames = Channel<CropFrame>(Channel.CONFLATED)

    init {
        viewModelScope.launch {
            val draft = continuations.find(route.mediaId)
            current.value = when {
                draft == null -> begin()?.let { cropping(it) } ?: EditorUiState.NotFound
                saver.wasSavedBefore(draft, consent::ask) -> cropping(draft, Save.Done)
                else -> cropping(draft)
            }
            for (frame in movedFrames) continuations.change(route.mediaId, EditOperation.Crop(frame))
        }
    }

    fun onFrameMoved(frame: CropFrame) {
        current.update { state -> if (state is EditorUiState.Cropping) state.copy(frame = frame, save = Save.NotStarted) else state }
        movedFrames.trySend(frame)
    }

    fun onSave() {
        val state = current.value as? EditorUiState.Cropping ?: return
        if (!state.canSave) return
        current.value = state.copy(save = Save.Running)
        viewModelScope.launch {
            val isSaved = saver.save(state.draft.copy(operation = EditOperation.Crop(state.frame)), consent::ask)
            current.value = state.copy(save = if (isSaved) Save.Done else Save.Failed)
        }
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

    private fun cropping(draft: EditDraft, save: Save = Save.NotStarted): EditorUiState = when (val operation = draft.operation) {
        is EditOperation.Crop -> EditorUiState.Cropping(draft, operation.frame, save)
    }

    @AssistedFactory
    interface Factory {
        fun create(route: Route.Editor): EditorViewModel
    }
}
