package purenav.app.transition

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import purenav.core.model.MediaId
import purenav.core.model.PhotoTransitionKey
import purenav.core.model.PhotoTransitionRole

@OptIn(ExperimentalSharedTransitionApi::class)
@RunWith(RobolectricTestRunner::class)
class SharedMediaTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theSamePhotoOnBothSidesIsShared() {
        assertTrue(transitionActiveMidway(from = 7, to = 7))
    }

    @Test
    fun differentPhotosAreNotShared() {
        assertFalse(transitionActiveMidway(from = 7, to = 8))
    }

    @Test
    fun withoutASharedLayoutThePhotoIsDrawnPlainly() {
        compose.setContent {
            Box(Modifier.sharedMedia(PhotoTransitionKey(MediaId(7), PhotoTransitionRole.Image), FlightLayer.Photo).size(40.dp).testTag("photo"))
        }
        compose.onNodeWithTag("photo").assertIsDisplayed()
    }

    private fun transitionActiveMidway(from: Long, to: Long): Boolean {
        var opened by mutableStateOf(false)
        lateinit var scope: SharedTransitionScope
        compose.mainClock.autoAdvance = false
        compose.setContent {
            SharedTransitionLayout {
                scope = this
                AnimatedContent(targetState = opened, label = "test") { isOpen ->
                    CompositionLocalProvider(
                        LocalSharedTransitionScope provides this@SharedTransitionLayout,
                        LocalNavAnimatedContentScope provides this,
                    ) {
                        val id = if (isOpen) to else from
                        val size = if (isOpen) 200.dp else 40.dp
                        Box(Modifier.sharedMedia(PhotoTransitionKey(MediaId(id), PhotoTransitionRole.Image), FlightLayer.Photo).size(size))
                    }
                }
            }
        }
        compose.mainClock.advanceTimeByFrame()
        compose.runOnUiThread { opened = true }
        Snapshot.sendApplyNotifications()
        repeat(5) { compose.mainClock.advanceTimeByFrame() }
        return scope.isTransitionActive
    }
}
