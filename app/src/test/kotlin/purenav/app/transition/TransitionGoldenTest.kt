package purenav.app.transition

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import coil3.annotation.ExperimentalCoilApi
import coil3.asImage
import coil3.compose.AsyncImagePreviewHandler
import coil3.compose.LocalAsyncImagePreviewHandler
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import purenav.app.gallery.GridContent
import purenav.app.gallery.GridPhotos
import purenav.app.gallery.GridUiState
import purenav.app.testing.captureScreenshot
import purenav.app.ui.PureTheme
import purenav.app.viewer.ViewerContent
import purenav.app.viewer.ViewerUiState
import purenav.core.data.Access
import purenav.core.model.MediaData
import purenav.core.model.MediaId
import purenav.core.model.ThumbnailSize

@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalCoilApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp-xhdpi")
class TransitionGoldenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun openingAndBack() {
        var open by mutableStateOf(false)
        var shown by mutableIntStateOf(4)
        var size by mutableStateOf(ThumbnailSize.Small)
        val photos = (1L..6L).map { MediaData(MediaId(it), "content://media/external/images/media/$it", 400, 300, 0) }
        val preview = AsyncImagePreviewHandler { photo().asImage() }
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CompositionLocalProvider(LocalInspectionMode provides true, LocalAsyncImagePreviewHandler provides preview) {
                PureTheme {
                    val motion = MaterialTheme.motionScheme
                    SharedTransitionLayout {
                        AnimatedContent(targetState = open, transitionSpec = { motion.flight() }, label = "golden") { viewer ->
                            CompositionLocalProvider(LocalSharedTransitionScope provides this@SharedTransitionLayout, LocalNavAnimatedContentScope provides this) {
                                if (viewer) {
                                    ViewerContent(ViewerUiState.Ready(photos[shown]), onRequestAccess = {}, onOpenSettings = {}, onTryAgain = {}, onPictureFailed = {})
                                } else {
                                    GridContent(GridUiState(Access.Granted, GridPhotos.Ready(photos), size = size), onRequestAccess = {}, onOpenSettings = {}, onTryAgain = {}, onOpenViewer = { id -> shown = photos.indexOfFirst { it.id == id }; open = true })
                                }
                            }
                        }
                    }
                }
            }
        }
        compose.mainClock.advanceTimeByFrame()
        sweep("open") { open = true }
        sweep("back") { open = false }
        compose.runOnUiThread { open = true }
        Snapshot.sendApplyNotifications()
        compose.mainClock.advanceTimeBy(1_500L)
        compose.runOnUiThread { shown = 1 }
        Snapshot.sendApplyNotifications()
        compose.mainClock.advanceTimeBy(100)
        sweep("backSwiped") { open = false }
        compose.runOnUiThread { size = ThumbnailSize.Large }
        Snapshot.sendApplyNotifications()
        compose.mainClock.advanceTimeBy(1_500L)
        sweep("openLarge") { open = true }
        sweep("backLarge") { open = false }
        size = ThumbnailSize.Small
        Snapshot.sendApplyNotifications()
        compose.mainClock.advanceTimeBy(100L)
        compose.onRoot().captureScreenshot("Transition_tapInFlight_before")
        compose.onRoot().performTouchInput { click(Offset(width * 0.25f, height * 0.4f)) }
        assertTrue(open)
        sweep("tapInFlight") {}
    }

    private fun sweep(name: String, change: () -> Unit) {
        compose.runOnUiThread(change)
        Snapshot.sendApplyNotifications()
        var elapsed = 0L
        for ((label, at) in listOf("0" to 16L, "100ms" to 100L, "200ms" to 200L, "end" to 1_500L)) {
            compose.mainClock.advanceTimeBy(at - elapsed)
            elapsed = at
            compose.onRoot().captureScreenshot("Transition_${name}_$label")
        }
    }

    private fun photo(): Bitmap = Bitmap.createBitmap(400, 300, Bitmap.Config.ARGB_8888).also { bitmap ->
        val canvas = Canvas(bitmap)
        canvas.drawColor(android.graphics.Color.rgb(0x8E, 0xB8, 0xE5))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = android.graphics.Color.rgb(0xE5, 0x6B, 0x4E)
        canvas.drawCircle(200f, 150f, 110f, paint)
        paint.color = android.graphics.Color.BLACK
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 12f
        canvas.drawRect(6f, 6f, 394f, 294f, paint)
    }
}
