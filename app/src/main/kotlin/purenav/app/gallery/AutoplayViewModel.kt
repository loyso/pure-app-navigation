package purenav.app.gallery

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield
import purenav.app.playback.AutoplayCondition
import purenav.app.playback.Borrower
import purenav.app.playback.Playback
import purenav.app.playback.Players
import purenav.app.playback.setSound
import purenav.core.data.SettingsStore

@HiltViewModel
class AutoplayViewModel @Inject constructor(
    private val store: SettingsStore,
    condition: AutoplayCondition,
    private val players: Players,
) : ViewModel() {
    private data class Place(val contentUri: String, val positionMs: Long)

    val isOn: StateFlow<Boolean> = combine(store.settings, condition.isMet) { settings, isMet -> settings.autoplay && isMet }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), false)

    var playing by mutableStateOf<Playback?>(null)
        private set

    var hasEnded by mutableStateOf(false)
        private set

    var unplayable by mutableStateOf(emptySet<String>())
        private set

    val interrupted: String? get() = left?.contentUri.takeIf { playing == null }

    private var left: Place? = null

    private var sound = false

    private val listener: Player.Listener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            hasEnded = playbackState == Player.STATE_ENDED
        }

        override fun onPlayerError(error: PlaybackException) {
            playing?.let { unplayable += it.contentUri }
            stop()
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (reason in reasonsToGoOnSilently) goOnSilently()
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

    init {
        viewModelScope.launch {
            store.settings.map { it.sound }.distinctUntilChanged().collect(::setSound)
        }
    }

    fun onSwitchSound() {
        viewModelScope.launch { store.change { it.copy(sound = !it.sound) } }
    }

    fun play(contentUri: String) {
        if (playing?.contentUri == contentUri) {
            playing?.player?.seekTo(0)
            resume()
        } else {
            val start = left?.takeIf { it.contentUri == contentUri }?.positionMs ?: 0
            borrow(contentUri, start)
            resume()
        }
    }

    fun takeOver(isInTheGrid: (contentUri: String) -> Boolean) {
        if (playing != null) return
        val shown = players.lent.find { isInTheGrid(it.contentUri) } ?: return
        if (shown.player.playbackState == Player.STATE_ENDED) left = null else borrow(shown.contentUri, startMs = 0)
    }

    private fun goOnSilently() {
        if (sound) {
            setSound(false)
            viewModelScope.launch { store.change { it.copy(sound = false) } }
        }
        resume()
    }

    private fun setSound(on: Boolean) {
        sound = on
        playing?.player?.setSound(on)
    }

    private fun borrow(contentUri: String, startMs: Long) {
        playing = players.lend(borrower, contentUri, startMs).apply {
            player.setSound(sound)
            player.addListener(listener)
        }
    }

    fun keepFrame(copy: () -> ImageBitmap?) {
        playing?.keepFrame(copy)
    }

    fun resume() {
        playing?.play()
    }

    fun giveAllAChance() {
        unplayable = emptySet()
    }

    fun hold() {
        playing?.hold()
    }

    fun leave() {
        viewModelScope.launch {
            yield()
            stop()
        }
    }

    fun stop() = players.giveBack(borrower)

    override fun onCleared() = stop()

    private companion object {
        val reasonsToGoOnSilently = setOf(Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY, Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS)
    }
}
