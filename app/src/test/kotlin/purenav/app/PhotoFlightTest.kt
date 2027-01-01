package purenav.app

import android.graphics.Bitmap
import android.graphics.Color
import androidx.activity.BackEventCompat
import androidx.compose.material3.MotionScheme
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import dagger.hilt.android.testing.UninstallModules
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onStart
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import purenav.app.di.DaoModule
import purenav.app.di.DatabaseModule
import purenav.app.di.PermissionModule
import purenav.app.di.SettingsModule
import purenav.app.di.SourceModule
import purenav.app.testing.PicturesRule
import purenav.app.testing.capturePixels
import purenav.app.testing.inMemoryDatabase
import purenav.app.transition.flightTime
import purenav.core.data.Access
import purenav.core.data.MediaSource
import purenav.core.data.PermissionStatus
import purenav.core.data.SettingsStore
import purenav.core.db.EditDraftDao
import purenav.core.db.MediaDao
import purenav.core.db.PureDatabase
import purenav.core.db.ShownVersionDao
import purenav.core.db.StackRow
import purenav.core.model.MediaWire
import purenav.core.testing.FakeMediaSource
import purenav.core.testing.FakePermissionStatus
import purenav.core.testing.FakeSettingsStore

@HiltAndroidTest
@UninstallModules(DatabaseModule::class, DaoModule::class, SourceModule::class, PermissionModule::class, SettingsModule::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class)
class PhotoFlightTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val pictures = PicturesRule()

    @get:Rule(order = 2)
    val compose = createAndroidComposeRule<MainActivity>()

    @BindValue
    val source: MediaSource = FakeMediaSource((1L..60L).map { MediaWire(it, "content://media/external/images/media/$it", 100, 100, 0, it, "image/jpeg", null) })

    @BindValue
    val permissions: PermissionStatus = FakePermissionStatus(Access.Granted)

    @BindValue
    val settings: SettingsStore = FakeSettingsStore()

    @BindValue
    val database: PureDatabase = inMemoryDatabase()

    private val slowRead = SlowDao(database.mediaDao())

    @BindValue
    val shownVersions: ShownVersionDao = database.shownVersionDao()

    @BindValue
    val drafts: EditDraftDao = database.editDraftDao()

    @BindValue
    val dao: MediaDao = slowRead

    @Test
    fun thePhotoIsThereInEveryFrameOfTheWayBack() {
        await("Photo 57")
        val cell = compose.onNodeWithContentDescription("Photo 57").fetchSemanticsNode().size
        val landing = compose.onNodeWithContentDescription("Photo 57").fetchSemanticsNode().boundsInRoot.center
        compose.onNodeWithContentDescription("Photo 57").performClick()
        await("Photo 57, 100 × 100")
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        for (frame in 0..FRAMES_OF_A_FLIGHT + 5) {
            nextFrame()
            val screen = compose.onRoot().capturePixels("back_$frame")
            val ofPhoto = screen.count(pictures.colorOf(57))
            assertTrue(ofPhoto >= cell.width * cell.height, "frame $frame shows $ofPhoto pixels of the photo")
            if (frame >= FRAMES_OF_A_FLIGHT - 3) assertEquals(pictures.colorOf(57), screen.getPixel(landing.x.toInt(), landing.y.toInt()), "the cell in frame $frame")
        }
    }

    @Test
    fun theTappedPhotoIsThereInEveryFrameWhileTheDatabaseIsStillReading() {
        await("Photo 57")
        slowRead.isOpen.value = false
        val cell = compose.onNodeWithContentDescription("Photo 57").fetchSemanticsNode().size
        tapAndHoldTheClock("Photo 57")
        for (frame in 0..12) {
            nextFrame()
            compose.onAllNodes(hasText("Loading photo")).assertCountEquals(0)
            val ofPhoto = compose.onRoot().capturePixels("open_$frame").count(pictures.colorOf(57))
            assertTrue(frame < FRAMES_OF_THE_RIPPLE || ofPhoto >= cell.width * cell.height * 9 / 10, "frame $frame shows $ofPhoto pixels of the photo")
        }
        nextFrame()
        compose.onNodeWithContentDescription("Photo 57, 100 × 100").assertExists()
    }

    @Test
    fun theGridStaysVisibleBehindAnOpeningPhoto() {
        await("Photo 57")
        val cell = widthOf("Photo 57")
        val screen = compose.onRoot().fetchSemanticsNode().size.width
        tapAndHoldTheClock("Photo 57")
        repeat(FRAMES_OF_THE_RIPPLE) { nextFrame() }
        var measured = 0
        while (true) {
            nextFrame()
            val done = (widthOf("Photo 57, 100 × 100") - cell) / (screen - cell)
            if (done > 0.9f) break
            val grid = compose.onRoot().capturePixels("behind_$measured").opacityOf(pictures.colorOf(60))
            assertTrue(done + grid > 1 - 2 * FADED_IN_A_FRAME, "the photo is $done there and the grid $grid visible")
            measured++
        }
        assertTrue(measured > 5, "only $measured moments measured")
    }

    @Test
    fun theGridFadesInOnTheWayBackAsItFadesOutOnTheWayIn() {
        await("Photo 57")
        tapAndHoldTheClock("Photo 57")
        val fadingOut = filmTheGrid("out")
        compose.mainClock.advanceTimeBy(1_000L)
        compose.waitForIdle()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        val fadingIn = filmTheGrid("in")
        fadingOut.zip(fadingIn).forEach { (out, back) -> assertEquals(1f, out + back, 2 * FADED_IN_A_FRAME, "out $fadingOut, in $fadingIn") }
    }

    @Test
    fun theSharpPhotoStaysOnTopOfItsThumbnailBothWays() {
        pictures.thumbnailColor = Color.MAGENTA
        await("Photo 57")
        tapAndHoldTheClock("Photo 57")
        val photo = compose.onNodeWithContentDescription("Photo 57, 100 × 100")
        repeat(FRAMES_OF_THE_RIPPLE) { nextFrame() }
        assertSharpFor(FRAMES_OF_A_FLIGHT - 2, "sharp_open")
        compose.mainClock.advanceTimeBy(1_000L)
        compose.waitForIdle()
        val atRest = photo.fetchSemanticsNode().boundsInRoot
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        assertSharpFor(FRAMES_OF_A_FLIGHT - 2, "sharp_back")
        assertTrue(photo.fetchSemanticsNode().boundsInRoot.width < atRest.width, "the photo hasn't moved")
    }

    @Test
    fun theThumbnailNeverSticksOutFromUnderThePhotoOnTheWayBack() {
        pictures.thumbnailColor = Color.MAGENTA
        await("Photo 57")
        compose.onNodeWithContentDescription("Photo 57").performClick()
        await("Photo 57, 100 × 100")
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        val thumbnailsBehind = List(FRAMES_OF_A_FLIGHT - 2) { frame ->
            if (frame == 0) compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
            nextFrame()
            compose.onRoot().capturePixels("under_$frame").count(Color.MAGENTA)
        }
        assertTrue(thumbnailsBehind.all { it == 0 }, "pixels of the thumbnail in each frame: $thumbnailsBehind")
    }

    private fun assertSharpFor(frames: Int, name: String) {
        repeat(frames) { frame ->
            nextFrame()
            val center = compose.onNodeWithContentDescription("Photo 57, 100 × 100").fetchSemanticsNode().boundsInRoot.center
            assertEquals(pictures.colorOf(57), compose.onRoot().capturePixels("${name}_$frame").getPixel(center.x.toInt(), center.y.toInt()), "$name, frame $frame")
        }
    }

    @Test
    fun theFlightIsOverWhenThePhotoArrives() {
        await("Photo 57")
        val screen = compose.onRoot().fetchSemanticsNode().size.width
        tapAndHoldTheClock("Photo 57")
        repeat(FRAMES_OF_THE_RIPPLE) { nextFrame() }
        val arrived = countFrames { widthOf("Photo 57, 100 × 100") >= screen - 1 }
        val over = countFrames { compose.onAllNodes(hasContentDescription("Photo 57")).fetchSemanticsNodes().isEmpty() }
        assertTrue(over <= 2, "the photo arrives after $arrived frames and the flight ends $over frames later")
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        repeat(FRAMES_BEFORE_THE_FADE) { nextFrame() }
        assertEquals(0f, compose.onRoot().capturePixels("over").opacityOf(pictures.colorOf(60)), 0.05f)
    }

    @Test
    fun theGridFollowsTheFingerOfABackSwipeFromTheBackground() {
        await("Photo 57")
        compose.onNodeWithContentDescription("Photo 57").performClick()
        await("Photo 57, 100 × 100")
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        val back = compose.activity.onBackPressedDispatcher
        compose.runOnUiThread { back.dispatchOnBackStarted(touchAt(0f)) }
        for (step in 1..25) {
            val progress = step / 50f
            compose.runOnUiThread { back.dispatchOnBackProgressed(touchAt(progress)) }
            nextFrame()
            val grid = compose.onRoot().capturePixels("finger_$step").opacityOf(pictures.colorOf(60))
            assertTrue(grid < progress + 0.1f, "at $progress of the swipe the grid is $grid visible")
        }
    }

    @Test
    fun goingBackInTheMiddleOfAnOpeningGoesOnFromTheSameBackground() {
        await("Photo 57")
        for ((name, goBack) in listOf("button" to ::pressBack, "swipe" to ::swipeBack)) {
            for (share in listOf(0.2f, 0.5f, 0.9f)) {
                tapAndHoldTheClock("Photo 57")
                repeat((FRAMES_OF_A_FLIGHT * share).toInt()) { nextFrame() }
                val grid = mutableListOf(gridNow())
                goBack { grid += gridNow() }
                grid.zipWithNext().forEach { (one, next) -> assertTrue(next <= one, "$name at $share: the opening has stopped, $grid") }
                repeat(20) {
                    nextFrame()
                    grid += gridNow()
                }
                grid.zipWithNext().forEach { (one, next) -> assertTrue(next in one - FADED_IN_A_FRAME * 2..one + FADED_IN_A_FRAME * 4, "$name at $share of the opening: $grid") }
                compose.mainClock.autoAdvance = true
                compose.waitForIdle()
                compose.onNodeWithContentDescription("Photo 57, 100 × 100").assertDoesNotExist()
            }
        }
    }

    @Test
    fun aBackSwipeThatOutlastsTheOpeningStillGoesBack() {
        await("Photo 57")
        tapAndHoldTheClock("Photo 57")
        repeat(10) { nextFrame() }
        swipeBack { compose.mainClock.advanceTimeBy(500) }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Photo 57, 100 × 100").assertDoesNotExist()
        compose.onNodeWithContentDescription("Photo 57").assertExists()
    }

    @Test
    fun afterACancelledBackSwipeThePhotosCanBeSwipedAgain() {
        await("Photo 57")
        compose.onNodeWithContentDescription("Photo 57").performClick()
        await("Photo 57, 100 × 100")
        compose.waitForIdle()
        val back = compose.activity.onBackPressedDispatcher
        compose.runOnUiThread {
            back.dispatchOnBackStarted(touchAt(0f))
            back.dispatchOnBackProgressed(touchAt(0.5f))
        }
        compose.waitForIdle()
        compose.runOnUiThread { back.dispatchOnBackCancelled() }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Photo 57, 100 × 100").performTouchInput { swipeLeft() }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Photo 56, 100 × 100").assertIsDisplayed()
    }

    private fun gridNow(): Float = compose.onRoot().capturePixels("now").opacityOf(pictures.colorOf(60))

    private fun pressBack(afterEachStep: () -> Unit) {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        afterEachStep()
    }

    private fun swipeBack(afterEachStep: () -> Unit) {
        val back = compose.activity.onBackPressedDispatcher
        compose.runOnUiThread { back.dispatchOnBackStarted(touchAt(0f)) }
        for (step in 1..6) {
            compose.runOnUiThread { back.dispatchOnBackProgressed(touchAt(step / 30f)) }
            nextFrame()
            afterEachStep()
        }
        compose.runOnUiThread { back.onBackPressed() }
    }

    private fun touchAt(progress: Float) = BackEventCompat(0f, 0f, progress, BackEventCompat.EDGE_LEFT)

    private fun countFrames(until: () -> Boolean): Int {
        var frames = 0
        while (!until()) {
            check(frames < 1_000) { "never happened" }
            nextFrame()
            frames++
        }
        return frames
    }

    private fun filmTheGrid(name: String): List<Float> {
        repeat(FRAMES_BEFORE_THE_FADE) { nextFrame() }
        return List(FRAMES_OF_A_FLIGHT) { moment ->
            nextFrame()
            compose.onRoot().capturePixels("${name}_$moment").opacityOf(pictures.colorOf(60))
        }
    }

    private fun tapAndHoldTheClock(description: String) {
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription(description).performClick()
    }

    private fun nextFrame() {
        compose.mainClock.advanceTimeByFrame()
        compose.waitForIdle()
    }

    private fun widthOf(description: String): Float = compose.onNodeWithContentDescription(description).fetchSemanticsNode().boundsInRoot.width

    private fun Bitmap.opacityOf(color: Int): Float {
        val seen = getPixel(20, 20)
        val background = getPixel(width - 1, 0)
        return (Color.red(background) - Color.red(seen)).toFloat() / (Color.red(background) - Color.red(color))
    }

    private fun Bitmap.count(color: Int): Int {
        val pixels = IntArray(width * height)
        getPixels(pixels, 0, width, 0, 0, width, height)
        return pixels.count { it == color }
    }

    private fun await(description: String) {
        compose.waitUntil(5_000) { compose.onAllNodes(hasContentDescription(description)).fetchSemanticsNodes().isNotEmpty() }
    }

    private class SlowDao(private val dao: MediaDao) : MediaDao by dao {
        val isOpen = MutableStateFlow(true)

        override fun observe(id: Long): Flow<StackRow?> = dao.observe(id).onStart { isOpen.first { it } }
    }

    private companion object {
        const val FRAMES_OF_THE_RIPPLE = 2
        const val FRAMES_BEFORE_THE_FADE = 2
        const val MILLIS_OF_A_FRAME = 16
        val FRAMES_OF_A_FLIGHT = MotionScheme.expressive().flightTime().inWholeMilliseconds.toInt() / MILLIS_OF_A_FRAME
        val FADED_IN_A_FRAME = 1f / FRAMES_OF_A_FLIGHT
    }
}
