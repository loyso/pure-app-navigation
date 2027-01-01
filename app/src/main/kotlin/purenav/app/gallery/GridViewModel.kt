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
import purenav.core.data.Gallery
import purenav.core.data.GalleryStatus
import purenav.core.data.MediaRepository
import purenav.core.data.Settings
import purenav.core.data.SettingsStore
import purenav.core.data.StoredPhotos
import purenav.core.model.Language
import purenav.core.model.ThemeChoice
import purenav.core.model.ThumbnailSize

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class GridViewModel @Inject constructor(
    repository: MediaRepository,
    private val gallery: Gallery,
    private val store: SettingsStore,
) : ViewModel() {
    val state: StateFlow<GridUiState> =
        combine(
            gallery.status,
            repository.all.onStart { if (isStarting()) emit(NOTHING_STORED) },
            store.settings,
            ::stateOf,
        )
            .distinctUntilChanged()
            .transformLatest { next ->
                if (next.photos == GridPhotos.Loading) delay(QUICK_READ_MS)
                emit(next)
            }
            .stateIn(viewModelScope, WhileOnScreen, GridUiState(gallery.current.access, GridPhotos.Starting, gallery.current.dialog))

    fun onResume() {
        gallery.checkAccess()
        gallery.readAgain()
    }

    fun onAccessAnswer(rationaleBefore: Boolean, rationaleAfter: Boolean) = gallery.onAccessAnswer(rationaleBefore, rationaleAfter)

    fun onTryAgain() = gallery.readAgain()

    fun onChooseSize(size: ThumbnailSize) {
        viewModelScope.launch { store.change { it.copy(size = size) } }
    }

    fun onChooseTheme(theme: ThemeChoice) {
        viewModelScope.launch { store.change { it.copy(theme = theme) } }
    }

    fun onChooseAutoplay(autoplay: Boolean) {
        viewModelScope.launch { store.change { it.copy(autoplay = autoplay) } }
    }

    fun onChooseLanguage(language: Language) {
        viewModelScope.launch { store.change { it.copy(language = language) } }
    }

    private fun isStarting() = state.value.photos == GridPhotos.Starting

    private fun stateOf(status: GalleryStatus, stored: StoredPhotos, settings: Settings) = GridUiState(
        status.access,
        when {
            status.access == Access.NeedsPermission -> GridPhotos.Ready(emptyList())
            stored.photos.isNotEmpty() || stored.indexedWith == status.access -> GridPhotos.Ready(stored.photos)
            else -> status.failure?.let(GridPhotos::Failed) ?: GridPhotos.Loading
        },
        status.dialog,
        settings.size,
        settings.theme,
        settings.autoplay,
    )

    private companion object {
        const val QUICK_READ_MS = 300L
        val NOTHING_STORED = StoredPhotos(emptyList(), indexedWith = null)
    }
}
