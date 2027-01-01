package purenav.app.viewer

import android.os.Bundle
import androidx.core.os.bundleOf
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

fun interface NewPlayer {
    operator fun invoke(): Player
}

data class Playback(val contentUri: String, val player: Player)

@HiltViewModel
class PlaybackViewModel @Inject constructor(saved: SavedStateHandle, private val newPlayer: NewPlayer) : ViewModel() {
    private data class Place(val contentUri: String, val positionMs: Long)

    private val current = MutableStateFlow<Playback?>(null)
    val playback: StateFlow<Playback?> = current.asStateFlow()

    private var left: Place? = saved.get<Bundle>(PLACE)?.let { Place(it.getString(VIDEO).orEmpty(), it.getLong(POSITION)) }

    init {
        saved.setSavedStateProvider(PLACE) { bundleOf(VIDEO to place()?.contentUri, POSITION to place()?.positionMs) }
    }

    fun open(contentUri: String) {
        if (current.value?.contentUri == contentUri) return
        release()
        val start = left?.takeIf { it.contentUri == contentUri }?.positionMs ?: 0
        val player = newPlayer().apply {
            setMediaItem(MediaItem.fromUri(contentUri), start)
            prepare()
        }
        current.value = Playback(contentUri, player)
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
