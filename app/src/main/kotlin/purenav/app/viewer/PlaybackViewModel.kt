package purenav.app.viewer

import android.os.Bundle
import androidx.core.os.bundleOf
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import purenav.core.data.SettingsStore

fun interface NewPlayer {
    operator fun invoke(): Player
}

data class Playback(val contentUri: String, val player: Player)

@HiltViewModel
class PlaybackViewModel @Inject constructor(
    saved: SavedStateHandle,
    private val settings: SettingsStore,
    private val newPlayer: NewPlayer,
) : ViewModel() {
    private data class Place(val contentUri: String, val positionMs: Long)

    private val current = MutableStateFlow<Playback?>(null)
    val playback: StateFlow<Playback?> = current.asStateFlow()

    private var sound = true

    private var left: Place? = saved.get<Bundle>(PLACE)?.let { Place(it.getString(VIDEO).orEmpty(), it.getLong(POSITION)) }

    init {
        saved.setSavedStateProvider(PLACE) { bundleOf(VIDEO to place()?.contentUri, POSITION to place()?.positionMs) }
        viewModelScope.launch {
            settings.settings.map { it.sound }.distinctUntilChanged().collect {
                sound = it
                current.value?.player?.setSound(it)
            }
        }
    }

    fun open(contentUri: String) {
        if (current.value?.contentUri == contentUri) return
        release()
        val start = left?.takeIf { it.contentUri == contentUri }?.positionMs ?: 0
        val player = newPlayer().apply {
            setSound(sound)
            setMediaItem(MediaItem.fromUri(contentUri), start)
            prepare()
        }
        current.value = Playback(contentUri, player)
    }

    fun onSwitchSound() {
        viewModelScope.launch { settings.change { it.copy(sound = !it.sound) } }
    }

    fun pause() {
        current.value?.player?.pause()
    }

    fun close(contentUri: String) {
        if (current.value?.contentUri == contentUri) release()
    }

    override fun onCleared() = release()

    private fun place(): Place? = current.value?.run { Place(contentUri, player.currentPosition) } ?: left

    private fun release() {
        left = place()
        current.value?.player?.release()
        current.value = null
    }

    private companion object {
        const val PLACE = "place"
        const val VIDEO = "video"
        const val POSITION = "position"
    }
}
