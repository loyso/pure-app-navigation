package purenav.app.transition

import androidx.compose.animation.EnterExitState
import androidx.compose.runtime.Composable
import androidx.navigation3.ui.LocalNavAnimatedContentScope

@Composable
fun isLeaving(): Boolean = LocalNavAnimatedContentScope.current.transition.targetState == EnterExitState.PostExit

@Composable
fun isArriving(): Boolean = LocalNavAnimatedContentScope.current.transition.run {
    currentState == EnterExitState.PreEnter && targetState == EnterExitState.Visible
}
