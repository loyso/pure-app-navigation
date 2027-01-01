package purenav.app.viewer

import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import purenav.core.model.MediaData

@Composable
fun PlaybackViewModel.playerOf(video: MediaData, isCurrent: Boolean, isAtRest: Boolean): Player? {
    val activity = LocalActivity.current as ComponentActivity
    val playback by playback.collectAsStateWithLifecycle()
    LifecycleStartEffect(this, video.contentUri, isCurrent, lifecycleOwner = activity) {
        onStopOrDispose {
            if (isCurrent && !activity.isChangingConfigurations) close(video.contentUri)
        }
    }
    LifecycleStartEffect(this, video.contentUri, isCurrent, isAtRest, lifecycleOwner = activity) {
        if (isCurrent && isAtRest) open(video.contentUri)
        if (isCurrent && !isAtRest) pause()
        onStopOrDispose {}
    }
    return playback?.takeIf { isCurrent && isAtRest && it.contentUri == video.contentUri }?.player
}
