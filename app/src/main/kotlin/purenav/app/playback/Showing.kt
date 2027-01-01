package purenav.app.playback

import androidx.compose.ui.graphics.ImageBitmap
import androidx.media3.common.Player

data class Showing(val contentUri: String, val player: Player?, val lastFrame: ImageBitmap?, val goesOnElsewhere: Boolean = false)
