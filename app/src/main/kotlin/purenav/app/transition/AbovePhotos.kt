package purenav.app.transition

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation3.ui.LocalNavAnimatedContentScope

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.abovePhotos(): Modifier {
    val shared = LocalSharedTransitionScope.current ?: return this
    val screen = LocalNavAnimatedContentScope.current
    val motion = MaterialTheme.motionScheme
    return with(shared) {
        with(screen) {
            this@abovePhotos
                .renderInSharedTransitionScopeOverlay(zIndexInOverlay = FlightLayer.Buttons.zIndex)
                .animateEnterExit(fadeIn(motion.flightFade()), fadeOut(motion.flightFade()))
        }
    }
}
