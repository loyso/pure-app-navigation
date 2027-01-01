package purenav.app.transition

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation3.ui.LocalNavAnimatedContentScope

@Composable
fun Modifier.fadingInFlight(): Modifier {
    val motion = MaterialTheme.motionScheme
    return with(LocalNavAnimatedContentScope.current) { this@fadingInFlight.animateEnterExit(fadeIn(motion.flightFade()), fadeOut(motion.flightFade())) }
}
