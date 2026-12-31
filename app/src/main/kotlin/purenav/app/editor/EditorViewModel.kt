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
import kotlinx.coroutines.launch
import purenav.core.data.ContinuationStore
import purenav.core.data.EditDraft
import purenav.core.data.EditSaver
import purenav.core.data.MediaRepository
import purenav.core.data.PhotoLookup
import purenav.core.model.CropFrame
import purenav.core.model.EditOperation
import purenav.core.model.turned
import purenav.core.model.MediaData
import purenav.core.nav.Route

@HiltViewModel(assistedFactory = EditorViewModel.Factory::class)
class EditorViewModel @AssistedInject constructor(
    @Assisted private val route: Route.Editor,
    private val continuations: ContinuationStore,
    private val repository: MediaRepository,
    private val saver: EditSaver,
) : ViewModel() {
    private val current = MutableStateFlow(repository.alreadySeen(route.mediaId)?.let { EditorUiState.Editing(newDraft(it)) } ?: EditorUiState.Loading)
    val state: StateFlow<EditorUiState> = current.asStateFlow()

    val consent = Consent()

    private val operations = Channel<EditOperation>(Channel.CONFLATED)

    init {
        viewModelScope.launch {
            val draft = continuations.find(route.mediaId)
            current.value = when {
                draft == null -> begin()?.let { EditorUiState.Editing(it) } ?: EditorUiState.NotFound
                saver.wasSavedBefore(draft, consent::ask) -> EditorUiState.Editing(draft, Save.Done)
                else -> EditorUiState.Editing(draft)
            }
            for (operation in operations) continuations.change(route.mediaId, operation)
        }
    }

    fun onFrameMoved(frame: CropFrame) = change { EditOperation.Crop(frame) }

    fun onRotate() = change(EditOperation::turned)

    fun onSave() {
        val state = current.value as? EditorUiState.Editing ?: return
        if (!state.canSave) return
        current.value = state.copy(save = Save.Running)
        viewModelScope.launch {
            val isSaved = saver.save(state.draft, consent::ask)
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

    private fun change(next: (EditOperation) -> EditOperation) {
        val state = current.value as? EditorUiState.Editing ?: return
        if (!state.canChange) return
        val operation = next(state.draft.operation)
        current.value = EditorUiState.Editing(state.draft.copy(operation = operation))
        operations.trySend(operation)
    }

    private fun newDraft(photo: MediaData) =
        EditDraft(route.mediaId, photo.contentUri, photo.width, photo.height, EditOperation.Nothing)

    @AssistedFactory
    interface Factory {
        fun create(route: Route.Editor): EditorViewModel
    }
}
