package purenav.app.transition

import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.Transition
import androidx.compose.runtime.Composable
import androidx.navigation3.ui.LocalNavAnimatedContentScope

@Composable
fun isAtRest(): Boolean {
    val screen = LocalNavAnimatedContentScope.current.transition
    val display = generateSequence<Transition<*>>(screen) { it.parentTransition }.last()
    return screen.targetState == EnterExitState.Visible && (screen.currentState == EnterExitState.Visible || display.currentState == display.targetState)
}
