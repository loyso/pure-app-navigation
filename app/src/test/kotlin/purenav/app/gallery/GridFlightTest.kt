package purenav.app.gallery

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import purenav.app.testing.PicturesRule
import purenav.app.testing.capturePixels
import purenav.app.transition.LocalSharedTransitionScope
import purenav.app.transition.flight
import purenav.app.transition.flightTime
import purenav.app.ui.PureTheme
import purenav.app.viewer.ViewerContent
import purenav.app.viewer.ViewerUiState
import purenav.core.data.Access
import purenav.core.model.MediaId
import purenav.core.model.ThumbnailSize

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h800dp-mdpi")
class GridFlightTest {
    @get:Rule(order = 0)
    val pictures = PicturesRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val gridState = LazyGridState()
    private val items = photos(*LongArray(400) { it + 1L })
    private var size by mutableStateOf(ThumbnailSize.Small)
    private var opened by mutableStateOf<MediaId?>(null)
    private val flightTime = SlowMotion.flightTime().inWholeMilliseconds

    @Test
    fun aFlightStartsAtTheOldGridAndEndsAtTheNewOne() = fliesFromTheOldGridToTheNewOne()

    @Test
    @Config(qualifiers = "+iw")
    fun aFlightFromRightToLeftStartsAtTheOldGridAndEndsAtTheNewOne() = fliesFromTheOldGridToTheNewOne()

    private fun fliesFromTheOldGridToTheNewOne() {
        showGridAt(200)
        for (new in listOf(ThumbnailSize.Large, ThumbnailSize.Medium, ThumbnailSize.Small)) {
            val old = picture("old")
            change(new)
            val first = picture("first")
            assertTrue(first.differsFrom(old) < 0.02f, "to $new the first frame differs by ${first.differsFrom(old)}")
            compose.mainClock.advanceTimeBy(flightTime / 2)
            val middle = picture("middle")
            compose.mainClock.advanceTimeBy(flightTime / 2 - 2 * MILLIS_OF_A_FRAME)
            val last = picture("last")
            compose.mainClock.autoAdvance = true
            compose.waitForIdle()
            val landed = picture("landed")
            assertTrue(last.differsFrom(landed) < 0.1f, "to $new the last frame differs by ${last.differsFrom(landed)}")
            assertTrue(middle.differsFrom(old) > 0.2f && middle.differsFrom(landed) > 0.2f, "to $new nothing flies")
        }
    }

    @Test
    fun anotherSizeInTheMiddleOfAFlightTurnsThePhotosAroundWhereTheyAre() {
        showGridAt(200)
        change(ThumbnailSize.Large)
        compose.mainClock.advanceTimeBy(flightTime / 2)
        val seen = picture("seen")
        change(ThumbnailSize.Medium)
        val next = picture("next")
        assertTrue(next.differsFrom(seen) < 0.1f, "the next frame differs by ${next.differsFrom(seen)}")
    }

    @Test
    fun aTapInTheMiddleOfAFlightOpensThePhotoThatIsSeenThere() = opensThePhotoSeenAt(x = 0.4f)

    @Test
    @Config(qualifiers = "+iw")
    fun aTapInTheMiddleOfAFlightFromRightToLeftOpensThePhotoThatIsSeenThere() = opensThePhotoSeenAt(x = 0.6f)

    private fun opensThePhotoSeenAt(x: Float) {
        showGridAt(200)
        change(ThumbnailSize.Large)
        compose.mainClock.advanceTimeBy(flightTime / 4)
        val seen = picture("tapped")
        val point = Offset(seen.width * x, seen.height * 0.65f)
        val color = seen.getPixel(point.x.toInt(), point.y.toInt())
        compose.onRoot().performTouchInput { down(point) }
        compose.mainClock.advanceTimeByFrame()
        compose.onRoot().performTouchInput { up() }
        val photo = checkNotNull(opened)
        assertEquals(color, pictures.colorOf(photo.value))
        val cell = compose.onNodeWithContentDescription("Photo ${photo.value}", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertFalse(cell.contains(point), "the finger is on the new cell of photo $photo already")
    }

    @Test
    fun aScrollInTheMiddleOfAFlightMovesEveryPhotoWithTheFinger() {
        showGridAt(200)
        change(ThumbnailSize.Large)
        compose.mainClock.advanceTimeBy(flightTime / 4)
        val before = picture("still")
        compose.runOnUiThread { gridState.dispatchRawDelta(SCROLL.toFloat()) }
        val after = picture("scrolled")
        val height = before.height - SCROLL
        val expected = Bitmap.createBitmap(before, 0, SCROLL, before.width, height)
        val moved = Bitmap.createBitmap(after, 0, 0, after.width, height)
        assertTrue(moved.differsFrom(expected) < 0.1f, "the photos differ by ${moved.differsFrom(expected)}")
    }

    @Test
    fun aPhotoOnItsWayOutOpensFromWhereItIsSeen() {
        showGridAt(200)
        change(ThumbnailSize.Large)
        compose.mainClock.advanceTimeBy(flightTime / 10)
        compose.onRoot().performTouchInput { down(Offset(width * 0.3f, height * 0.97f)) }
        compose.mainClock.advanceTimeByFrame()
        compose.onRoot().performTouchInput { up() }
        assertNotNull(opened)
        repeat(2) {
            compose.mainClock.advanceTimeByFrame()
            compose.waitForIdle()
        }
        assertTrue(picture("leaving_start").colorsInTheMiddle() > 1, "the photo has jumped to its place on the photo screen")
        compose.mainClock.advanceTimeBy(2 * flightTime)
        assertEquals(1, picture("leaving_end").colorsInTheMiddle())
    }

    private fun showGridAt(index: Int) {
        pictures.painted = { id -> Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888).apply { eraseColor(pictures.colorOf(id)) } }
        compose.setContent {
            PureTheme {
                MaterialTheme(motionScheme = SlowMotion) {
                    val motion = MaterialTheme.motionScheme
                    SharedTransitionLayout {
                        AnimatedContent(targetState = opened, transitionSpec = { motion.flight() }, label = "opening") { photo ->
                            CompositionLocalProvider(LocalSharedTransitionScope provides this@SharedTransitionLayout, LocalNavAnimatedContentScope provides this) {
                                if (photo != null) {
                                    ViewerContent(ViewerUiState.Ready(items.first { it.id == photo }), onRequestAccess = {}, onOpenSettings = {}, onTryAgain = {}, onPictureFailed = {})
                                } else {
                                    GridContent(
                                        state = GridUiState(Access.Granted, GridPhotos.Ready(items), size = size),
                                        onRequestAccess = {},
                                        onOpenSettings = {},
                                        onTryAgain = {},
                                        onOpenViewer = { opened = it },
                                        gridState = gridState,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        compose.runOnIdle { gridState.requestScrollToItem(index) }
        compose.waitForIdle()
    }

    private fun change(new: ThumbnailSize) {
        compose.mainClock.autoAdvance = false
        size = new
        compose.mainClock.advanceTimeByFrame()
        compose.waitForIdle()
    }

    private fun picture(name: String): Bitmap = compose.onRoot().capturePixels("size_flight_$name")

    private fun Bitmap.differsFrom(other: Bitmap): Float {
        val here = pixels()
        val there = other.pixels()
        return here.indices.count { abs(Color.red(here[it]) - Color.red(there[it])) > 20 }.toFloat() / here.size
    }

    private fun Bitmap.colorsInTheMiddle(): Int {
        val side = width / 2
        return Bitmap.createBitmap(this, (width - side) / 2, (height - side) / 2, side, side).pixels().distinct().size
    }

    private fun Bitmap.pixels() = IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) }

    private companion object {
        const val MILLIS_OF_A_FRAME = 16L
        const val SCROLL = 60
    }
}

private object SlowMotion : MotionScheme by MotionScheme.expressive() {
    private const val TIMES_SLOWER = 4

    override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> {
        val normal = MotionScheme.expressive().slowSpatialSpec<T>() as SpringSpec<T>
        return spring(normal.dampingRatio, normal.stiffness / (TIMES_SLOWER * TIMES_SLOWER))
    }
}
