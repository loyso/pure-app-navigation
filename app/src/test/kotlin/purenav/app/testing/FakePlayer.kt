package purenav.app.testing

import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlin.time.Duration.Companion.seconds

@OptIn(UnstableApi::class)
class FakePlayer : SimpleBasePlayer(Looper.getMainLooper()) {
    private var state = State.Builder().setAvailableCommands(Player.Commands.Builder().addAllCommands().build()).build()

    var isReleased = false
        private set

    var silencesOthers = false
        private set

    val address: String get() = state.playlist.single().mediaItem.localConfiguration?.uri.toString()

    fun renderFirstFrame() = become { setVideoSize(VideoSize(160, 90)).setNewlyRenderedFirstFrame(true) }

    fun end() = become { setPlaybackState(STATE_ENDED) }

    fun losesHeadphones() = become { setPlayWhenReady(false, PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY) }

    fun losesFocus() = become { setPlayWhenReady(false, PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS) }

    fun fail() = become {
        setPlaybackState(STATE_IDLE).setPlayerError(PlaybackException("damaged", null, PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED))
    }

    override fun getState() = state

    override fun handleSetMediaItems(mediaItems: List<MediaItem>, startIndex: Int, startPositionMs: Long) = become {
        setPlaylist(mediaItems.map { MediaItemData.Builder(it).setMediaItem(it).setIsSeekable(true).setDurationUs(65.seconds.inWholeMicroseconds).build() })
        setContentPositionMs(startPositionMs)
    }

    override fun handlePrepare() = become { setPlaybackState(STATE_READY) }

    override fun handleSetPlayWhenReady(playWhenReady: Boolean) = become { setPlayWhenReady(playWhenReady, PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST) }

    override fun handleSeek(mediaItemIndex: Int, positionMs: Long, seekCommand: Int) = become {
        setContentPositionMs(if (positionMs == C.TIME_UNSET) 0 else positionMs)
    }

    override fun handleSetVolume(volume: Float, volumeOperationType: Int) = become { setVolume(volume) }

    override fun handleSetAudioAttributes(audioAttributes: AudioAttributes, handleAudioFocus: Boolean) = become {
        silencesOthers = handleAudioFocus
        setAudioAttributes(audioAttributes)
    }

    override fun handleSetVideoOutput(videoOutput: Any) = become {}

    override fun handleClearVideoOutput(videoOutput: Any?) = become {}

    override fun handleRelease() = become { isReleased = true }

    private fun become(change: State.Builder.() -> Unit): ListenableFuture<*> {
        state = state.buildUpon().setNewlyRenderedFirstFrame(false).apply(change).build()
        if (!isReleased) invalidateState()
        return Futures.immediateVoidFuture()
    }
}
