package purenav.app.gallery

import android.view.TextureView
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LocalPinnableContainer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.core.view.descendants
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.ContentFrame
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import kotlin.math.roundToInt

@OptIn(UnstableApi::class)
@Composable
fun PlayingVideo(player: Player, description: String, onClick: () -> Unit, modifier: Modifier, untilFirstFrame: @Composable () -> Unit) {
    val cell = LocalPinnableContainer.current
    DisposableEffect(cell) {
        val pinned = cell?.pin()
        onDispose { pinned?.release() }
    }
    Box(
        modifier
            .clipToBounds()
            .clickable(interactionSource = null, indication = null, onClick = onClick)
            .clearAndSetSemantics { contentDescription = description },
    ) {
        ContentFrame(
            player = player,
            modifier = Modifier.fillMaxSize(),
            surfaceType = SURFACE_TYPE_TEXTURE_VIEW,
            contentScale = ContentScale.Crop,
            shutter = untilFirstFrame,
        )
    }
}

fun ViewGroup.copyPlayingVideo(): ImageBitmap? {
    val video = descendants.filterIsInstance<TextureView>().firstOrNull { it.isAvailable } ?: return null
    val fitting = minOf(width.toFloat() / video.width, height.toFloat() / video.height)
    return video.getBitmap((video.width * fitting).roundToInt(), (video.height * fitting).roundToInt())?.asImageBitmap()
}
