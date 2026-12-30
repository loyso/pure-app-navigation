package purenav.app.transition

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import purenav.core.model.PhotoTransitionKey

val LocalSharedTransitionScope = staticCompositionLocalOf<SharedTransitionScope?> { null }

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedMedia(key: PhotoTransitionKey, layer: FlightLayer): Modifier {
    val shared = LocalSharedTransitionScope.current ?: return this
    val visibility = LocalNavAnimatedContentScope.current
    val motion = MaterialTheme.motionScheme
    return with(shared) {
        val photo = rememberSharedContentState(key)
        val isComingBack = visibility.transition.targetState == EnterExitState.Visible
        this@sharedMedia.sharedBounds(
            sharedContentState = photo,
            animatedVisibilityScope = visibility,
            enter = EnterTransition.None,
            exit = ExitTransition.None,
            boundsTransform = { _, _ -> motion.flightBounds() },
            resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
            zIndexInOverlay = layer.zIndex,
        ).drawWithContent {
            val isUnderThePhoto = layer == FlightLayer.Thumbnail && isComingBack && isTransitionActive && photo.isMatchFound
            if (!isUnderThePhoto) drawContent()
        }
    }
}
