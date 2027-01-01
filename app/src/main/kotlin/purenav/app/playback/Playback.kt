package purenav.app.playback

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.media3.common.Player

class Playback(val contentUri: String, val player: Player) {
    var lastFrame by mutableStateOf<ImageBitmap?>(null)
        private set

    private var hasPicture = false
    private var goesOnLater = false

    private val listener = object : Player.Listener {
        override fun onRenderedFirstFrame() {
            hasPicture = true
            lastFrame = null
        }
    }

    init {
        player.addListener(listener)
    }

    fun keepFrame(copy: () -> ImageBitmap?) {
        if (hasPicture) lastFrame = copy()
    }

    fun hold() {
        if (player.playWhenReady) goesOnLater = true
        hasPicture = false
        player.pause()
    }

    fun goOn() {
        if (goesOnLater) play()
    }

    fun play() {
        goesOnLater = false
        player.play()
    }

    fun end() = player.removeListener(listener)
}
