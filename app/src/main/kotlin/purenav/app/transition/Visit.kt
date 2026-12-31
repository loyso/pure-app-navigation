package purenav.app.transition

import androidx.activity.compose.BackHandler
import androidx.compose.animation.EnterExitState
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation3.ui.LocalNavAnimatedContentScope

@Composable
fun Visit(onBack: () -> Unit, isOnTop: Boolean = !isLeaving(), content: @Composable () -> Unit) {
    BackHandler(enabled = isOnTop && isArriving(), onBack = onBack)
    Box(Modifier.touchableWhile(isOnTop || !isLeaving())) {
        content()
    }
}

@Composable
private fun isLeaving(): Boolean = LocalNavAnimatedContentScope.current.transition.targetState == EnterExitState.PostExit

@Composable
private fun isArriving(): Boolean = LocalNavAnimatedContentScope.current.transition.run {
    currentState == EnterExitState.PreEnter && targetState == EnterExitState.Visible
}
