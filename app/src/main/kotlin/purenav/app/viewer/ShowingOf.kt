package purenav.app.viewer

import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.LifecycleStartEffect
import purenav.app.playback.Showing
import purenav.core.model.MediaData

@Composable
fun PlaybackViewModel.showingOf(video: MediaData, isCurrent: Boolean, isAtRest: Boolean): Showing? {
    val activity = LocalActivity.current as ComponentActivity
    val playback by playback.collectAsState()
    val mine = playback?.takeIf { isCurrent && it.contentUri == video.contentUri }
    val player = mine?.player?.takeIf { isAtRest }
    val copy = rememberLastFrame(player)
    LifecycleStartEffect(this, video.contentUri, isCurrent, lifecycleOwner = activity) {
        onStopOrDispose {
            if (isCurrent && !activity.isChangingConfigurations) close(video.contentUri)
        }
    }
    LifecycleStartEffect(this, video.contentUri, isCurrent, isAtRest, lifecycleOwner = activity) {
        if (isCurrent && isAtRest) open(video.contentUri)
        if (isCurrent && !isAtRest) hold(copy)
        onStopOrDispose {}
    }
    if (!isCurrent) return null
    return Showing(video.contentUri, player, copy ?: lastFrameOf(video.contentUri), goesOnElsewhere = mine == null)
}
