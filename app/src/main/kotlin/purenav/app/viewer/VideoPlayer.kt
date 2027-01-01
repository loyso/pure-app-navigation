package purenav.app.viewer

import android.content.Context
import android.os.Build
import android.view.accessibility.AccessibilityManager
import androidx.annotation.OptIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.media3.common.Player
import androidx.media3.common.util.ExperimentalApi
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.material3.Player
import androidx.media3.ui.compose.material3.PlayerDefaults
import androidx.media3.ui.compose.material3.buttons.MuteButton
import androidx.media3.ui.compose.material3.indicator.DurationText
import androidx.media3.ui.compose.state.rememberPlayPauseButtonState
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import purenav.app.R
import purenav.app.insets.insideSafeArea
import purenav.app.ui.Spacing

@OptIn(UnstableApi::class, ExperimentalApi::class)
@Composable
fun VideoPlayer(player: Player, onSwitchSound: () -> Unit, modifier: Modifier = Modifier, untilFirstFrame: @Composable () -> Unit) {
    val isPlaying = !rememberPlayPauseButtonState(player).showPlay
    var showsControls by rememberSaveable { mutableStateOf(true) }
    var isTouched by remember { mutableStateOf(false) }
    val context = LocalContext.current
    LaunchedEffect(isPlaying) { if (!isPlaying) showsControls = true }
    LaunchedEffect(isPlaying, showsControls, isTouched) {
        if (isPlaying && showsControls && !isTouched && !context.isExploredByTouch()) {
            delay(context.timeToReach(controlsStay))
            showsControls = false
        }
    }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Player(
            player = player,
            modifier = modifier
                .fillMaxSize()
                .then(if (isPlaying) Modifier.keepScreenOn() else Modifier)
                .whileTouched { isTouched = it }
                .clickable(
                    interactionSource = null,
                    indication = null,
                    onClickLabel = stringResource(if (showsControls) R.string.hide_controls else R.string.show_controls),
                ) { showsControls = !showsControls },
            shutter = untilFirstFrame,
            showControls = showsControls,
            centerControls = { it, isShown -> PlayerDefaults.CenterControls(it, isShown, Modifier.fillMaxWidth(), backSecondary = {}, forwardSecondary = {}) },
            bottomControls = { it, isShown ->
                PlayerDefaults.BottomControls(
                    player = it,
                    visible = isShown,
                    modifier = Modifier.insideSafeArea(),
                    right = {
                        DurationText(it, Modifier.padding(start = Spacing.besideTime))
                        MuteButton(it, onClick = { onSwitchSound() })
                    },
                )
            },
        )
    }
}

private fun Modifier.whileTouched(onTouched: (Boolean) -> Unit): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        try {
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                onTouched(event.changes.any { it.pressed })
            } while (event.changes.any { it.pressed })
        } finally {
            onTouched(false)
        }
    }
}

private fun Context.isExploredByTouch() = getSystemService(AccessibilityManager::class.java).isTouchExplorationEnabled

private fun Context.timeToReach(usual: Duration): Duration =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        getSystemService(AccessibilityManager::class.java)
            .getRecommendedTimeoutMillis(usual.inWholeMilliseconds.toInt(), AccessibilityManager.FLAG_CONTENT_CONTROLS).milliseconds
    } else {
        usual
    }

private val controlsStay = 3.seconds
