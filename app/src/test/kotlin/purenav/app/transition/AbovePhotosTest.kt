package purenav.app.transition

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import purenav.app.testing.capturePixels
import purenav.core.model.MediaId
import purenav.core.model.PhotoTransitionKey
import purenav.core.model.PhotoTransitionRole

@OptIn(ExperimentalSharedTransitionApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AbovePhotosTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun aFlyingPhotoPassesUnderTheButton() {
        var opened by mutableStateOf(false)
        val photo = PhotoTransitionKey(MediaId(7), PhotoTransitionRole.Image)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            SharedTransitionLayout {
                AnimatedContent(targetState = opened, label = "test") { isOpen ->
                    CompositionLocalProvider(
                        LocalSharedTransitionScope provides this@SharedTransitionLayout,
                        LocalNavAnimatedContentScope provides this,
                    ) {
                        Box(Modifier.fillMaxSize()) {
                            Box(Modifier.sharedMedia(photo, if (isOpen) FlightLayer.Photo else FlightLayer.Thumbnail).then(if (isOpen) Modifier.fillMaxSize() else Modifier.size(200.dp)).background(Color.Red))
                            if (!isOpen) Box(Modifier.align(Alignment.TopStart).abovePhotos().size(40.dp).background(Color.Blue))
                        }
                    }
                }
            }
        }
        compose.mainClock.advanceTimeByFrame()
        assertEquals(android.graphics.Color.BLUE, cornerColor("resting"))
        compose.runOnUiThread { opened = true }
        Snapshot.sendApplyNotifications()
        repeat(4) { compose.mainClock.advanceTimeByFrame() }
        val midway = cornerColor("midway")
        assertTrue(android.graphics.Color.blue(midway) > 0, "only the photo is left in the corner: ${Integer.toHexString(midway)}")
        compose.mainClock.advanceTimeBy(1_500L)
        assertEquals(android.graphics.Color.RED, cornerColor("open"))
    }

    private fun cornerColor(name: String): Int = compose.onRoot().capturePixels("above_photos_$name").getPixel(10, 10)
}
