package purenav.app.gallery

import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import purenav.app.testing.PicturesRule
import purenav.core.data.Access
import purenav.core.model.MediaId
import purenav.core.model.ThumbnailSize

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h800dp-mdpi")
class PinchTest {
    @get:Rule(order = 0)
    val pictures = PicturesRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val gridState = LazyGridState()
    private val items = photos(*LongArray(400) { it + 1L })
    private var size by mutableStateOf(ThumbnailSize.Small)
    private val chosen = mutableListOf<ThumbnailSize>()
    private var opened: MediaId? = null

    @Test
    fun aSizeIsReachedWhenTheFingersHaveSpreadAsMuchAsThePhotosGrow() {
        val pinch = Pinch(ThumbnailSize.Small)
        assertNull(pinch.spreadBy(1.3f))
        assertEquals(ThumbnailSize.Medium, pinch.spreadBy(1.05f))
        assertNull(pinch.spreadBy(1.4f))
        assertEquals(ThumbnailSize.Large, pinch.spreadBy(1.1f))
    }

    @Test
    fun aTremblingHandDoesNotFlipTheSizeBack() {
        val pinch = Pinch(ThumbnailSize.Small)
        assertEquals(ThumbnailSize.Medium, pinch.spreadBy(1.35f))
        repeat(5) {
            assertNull(pinch.spreadBy(0.9f))
            assertNull(pinch.spreadBy(1 / 0.9f))
        }
    }

    @Test
    fun spreadingPastTheLargestSizeIsForgotten() {
        val pinch = Pinch(ThumbnailSize.Large)
        assertNull(pinch.spreadBy(5f))
        assertEquals(ThumbnailSize.Medium, pinch.spreadBy(0.6f))
    }

    @Test
    fun fingersMovingApartMakeThePhotosLargerAndTheMenuSaysSo() {
        showGridAt(200)
        pinch(from = 100f, to = 145f)
        assertEquals(listOf(ThumbnailSize.Medium), chosen)
        compose.onNodeWithContentDescription("Menu").performClick()
        compose.onNodeWithText("Medium").assertIsSelected()
    }

    @Test
    fun oneLongPinchGoesThroughEverySizeAndBack() {
        showGridAt(200)
        gesture {
            land(100f)
            spread(from = 100f, to = 260f)
            spread(from = 260f, to = 80f)
            lift()
        }
        assertEquals(listOf(ThumbnailSize.Medium, ThumbnailSize.Large, ThumbnailSize.Medium, ThumbnailSize.Small), chosen)
    }

    @Test
    fun thePhotoBetweenTheFingersStaysAtItsHeight() = thePhotoAtStays(Offset(150f, 200f))

    @Test
    @Config(qualifiers = "+iw")
    fun fromRightToLeftThePhotoBetweenTheFingersStaysAtItsHeight() = thePhotoAtStays(Offset(150f, 200f))

    private fun thePhotoAtStays(place: Offset) {
        showGridAt(200)
        val photo = photoAt(place)
        val height = centerOf(photo)
        pinch(from = 60f, to = 130f, at = place)
        assertEquals(ThumbnailSize.Large, size)
        assertTrue(abs(centerOf(photo) - height) <= 1, "photo $photo was at $height, now at ${centerOf(photo)}")
    }

    @Test
    fun anUprightPinchDoesNotScroll() {
        showGridAt(200)
        val before = position()
        pinch(from = 100f, to = 120f, along = UPRIGHT)
        assertEquals(before, position())
        pinch(from = 100f, to = 145f, along = UPRIGHT)
        assertEquals(ThumbnailSize.Medium, size)
    }

    @Test
    fun aPinchWithOneFingerAtRestCounts() {
        showGridAt(200)
        gesture {
            down(0, Offset(100f, 400f))
            down(1, Offset(200f, 400f))
            glide(1, from = Offset(200f, 400f), to = Offset(260f, 430f))
            lift()
        }
        assertEquals(listOf(ThumbnailSize.Medium), chosen)
    }

    @Test
    fun aSecondFingerTurnsAScrollIntoAPinch() {
        showGridAt(200)
        var scrolled = 0 to 0
        gesture {
            down(0, Offset(150f, 500f))
            glide(0, from = Offset(150f, 500f), to = Offset(150f, 400f))
        }
        compose.runOnIdle { scrolled = position() }
        assertNotEquals(200 to 0, scrolled)
        gesture {
            down(1, Offset(250f, 400f))
            glide(1, from = Offset(250f, 400f), to = Offset(270f, 400f))
        }
        compose.runOnIdle {
            assertEquals(scrolled, position())
            assertTrue(!gridState.isScrollInProgress)
        }
        gesture {
            glide(1, from = Offset(270f, 400f), to = Offset(300f, 400f))
            lift()
        }
        assertEquals(ThumbnailSize.Medium, size)
    }

    @Test
    fun twoFingersMovingTogetherScroll() {
        showGridAt(200)
        val before = gridState.firstVisibleItemIndex
        gesture {
            land(100f)
            repeat(STEPS) {
                updatePointerBy(0, Offset(0f, -20f))
                updatePointerBy(1, Offset(0f, -20f))
                move()
            }
            lift()
        }
        assertEquals(emptyList(), chosen)
        assertTrue(gridState.firstVisibleItemIndex > before)
    }

    @Test
    fun aFingerScrollsNextToAFingerAtRest() {
        showGridAt(200)
        val before = gridState.firstVisibleItemIndex
        gesture {
            down(0, Offset(330f, 500f))
            down(1, Offset(30f, 400f))
            glide(0, from = Offset(330f, 500f), to = Offset(330f, 300f))
            lift()
        }
        assertEquals(emptyList(), chosen)
        assertTrue(gridState.firstVisibleItemIndex > before)
    }

    @Test
    fun aTapWithTwoFingersOpensNothingAndATapWithOneStillOpens() {
        showGridAt(200)
        gesture {
            land(200f)
            advanceEventTime(50)
            lift()
        }
        assertNull(opened)
        gesture {
            down(0, Offset(150f, 400f))
            up(0)
        }
        assertEquals(MediaId(photoAt(Offset(150f, 400f))), opened)
    }

    @Test
    fun theFingerThatLeavesLastNeitherScrollsNorOpens() {
        showGridAt(200)
        var landed = 0 to 0
        gesture {
            land(100f)
            spread(from = 100f, to = 145f)
            up(1)
        }
        compose.runOnIdle { landed = position() }
        gesture {
            glide(0, from = center - Offset(72.5f, 0f), to = center - Offset(72.5f, 200f))
            up(0)
        }
        assertEquals(landed, position())
        assertNull(opened)
        assertEquals(ThumbnailSize.Medium, size)
    }

    @Test
    fun aPinchInTheMiddleOfAFlightTurnsItAround() {
        showGridAt(200)
        compose.mainClock.autoAdvance = false
        pinch(from = 100f, to = 145f)
        repeat(3) { compose.mainClock.advanceTimeByFrame() }
        pinch(from = 145f, to = 100f)
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertEquals(listOf(ThumbnailSize.Medium, ThumbnailSize.Small), chosen)
        assertNull(opened)
    }

    @Test
    fun aScrollAfterAPinchPicksTheMiddleAgain() {
        showGridAt(200)
        pinch(from = 100f, to = 145f, at = Offset(150f, 100f))
        gesture {
            down(0, center)
            glide(0, from = center, to = center - Offset(0f, 100f))
            up(0)
        }
        val middle = photoAt(Offset(205.5f, 400f))
        val height = centerOf(middle)
        size = ThumbnailSize.Large
        compose.waitForIdle()
        assertTrue(abs(centerOf(middle) - height) <= 1)
    }

    private fun showGridAt(index: Int) {
        compose.setContent {
            MaterialTheme {
                GridContent(
                    state = GridUiState(Access.Granted, GridPhotos.Ready(items), size = size),
                    onRequestAccess = {},
                    onOpenSettings = {},
                    onTryAgain = {},
                    onOpenViewer = { opened = it },
                    gridState = gridState,
                    onChooseSize = {
                        chosen += it
                        size = it
                    },
                )
            }
        }
        compose.runOnIdle { gridState.requestScrollToItem(index) }
        compose.waitForIdle()
    }

    private fun gesture(block: TouchInjectionScope.() -> Unit) {
        compose.onRoot().performTouchInput(block)
        compose.waitForIdle()
    }

    private fun pinch(from: Float, to: Float, at: Offset? = null, along: Offset = LEVEL) = gesture {
        land(from, at ?: center, along)
        spread(from, to, at ?: center, along)
        lift()
    }

    private fun TouchInjectionScope.land(apart: Float, at: Offset = center, along: Offset = LEVEL) {
        down(0, at - along * (apart / 2))
        down(1, at + along * (apart / 2))
    }

    private fun TouchInjectionScope.spread(from: Float, to: Float, at: Offset = center, along: Offset = LEVEL) {
        for (step in 1..STEPS) {
            val apart = from + (to - from) * step / STEPS
            updatePointerTo(0, at - along * (apart / 2))
            updatePointerTo(1, at + along * (apart / 2))
            move()
        }
    }

    private fun TouchInjectionScope.glide(finger: Int, from: Offset, to: Offset) {
        for (step in 1..STEPS) moveTo(finger, from + (to - from) * (step.toFloat() / STEPS))
    }

    private fun TouchInjectionScope.lift() {
        up(0)
        up(1)
    }

    private fun position() = gridState.firstVisibleItemIndex to gridState.firstVisibleItemScrollOffset

    private fun photoAt(place: Offset): Long {
        val top = gridState.layoutInfo.viewportStartOffset
        return gridState.layoutInfo.visibleItemsInfo
            .filter { it.key is Long }
            .minBy { (Offset(it.offset.x + it.size.width / 2f, it.offset.y - top + it.size.height / 2f) - place).getDistance() }
            .key as Long
    }

    private fun centerOf(id: Long): Int = gridState.layoutInfo.visibleItemsInfo.first { it.key == id }.let { it.offset.y + it.size.height / 2 }

    private companion object {
        const val STEPS = 12
        val LEVEL = Offset(1f, 0f)
        val UPRIGHT = Offset(0f, 1f)
    }
}
