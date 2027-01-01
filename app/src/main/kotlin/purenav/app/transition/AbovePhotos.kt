package purenav.app.transition

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.abovePhotos(): Modifier {
    val shared = LocalSharedTransitionScope.current ?: return this
    return with(shared) { this@abovePhotos.renderInSharedTransitionScopeOverlay(zIndexInOverlay = FlightLayer.Buttons.zIndex).fadingInFlight() }
}
