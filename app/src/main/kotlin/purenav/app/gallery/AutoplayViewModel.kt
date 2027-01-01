package purenav.app.gallery

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import purenav.app.playback.AutoplayCondition
import purenav.app.playback.Borrower
import purenav.app.playback.Playback
import purenav.app.playback.Players
import purenav.app.playback.setSound
import purenav.core.data.SettingsStore

@HiltViewModel
class AutoplayViewModel @Inject constructor(store: SettingsStore, condition: AutoplayCondition, private val players: Players) : ViewModel() {
    private data class Place(val contentUri: String, val positionMs: Long)

    val isOn: StateFlow<Boolean> = combine(store.settings, condition.isMet) { settings, isMet -> settings.autoplay && isMet }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), false)

    var playing by mutableStateOf<Playback?>(null)
        private set

    var hasEnded by mutableStateOf(false)
        private set

    var unplayable by mutableStateOf(emptySet<String>())
        private set

    private var left: Place? = null

    private val listener: Player.Listener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            hasEnded = playbackState == Player.STATE_ENDED
        }

        override fun onPlayerError(error: PlaybackException) {
            playing?.let { unplayable += it.contentUri }
            stop()
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY) resume()
        }
    }

    private val borrower: Borrower = Borrower { positionMs ->
        playing?.run {
            player.removeListener(listener)
            left = Place(contentUri, positionMs).takeUnless { hasEnded }
        }
        playing = null
        hasEnded = false
    }

    fun play(contentUri: String) {
        if (playing?.contentUri == contentUri) {
            playing?.player?.seekTo(0)
        } else {
            val start = left?.takeIf { it.contentUri == contentUri }?.positionMs ?: 0
            val player = players.lend(borrower, contentUri, start)
            player.setSound(false)
            player.addListener(listener)
            playing = Playback(contentUri, player)
        }
        resume()
    }

    fun resume() {
        playing?.player?.play()
    }

    fun pause() {
        playing?.player?.pause()
    }

    fun stop() = players.giveBack(borrower)

    override fun onCleared() = stop()
}
