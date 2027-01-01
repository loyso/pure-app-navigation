package purenav.app

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import androidx.activity.BackEventCompat
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.core.app.ApplicationProvider
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import dagger.hilt.android.testing.UninstallModules
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import purenav.app.di.DatabaseModule
import purenav.app.di.PermissionModule
import purenav.app.di.PlayerModule
import purenav.app.di.SettingsModule
import purenav.app.di.SourceModule
import purenav.app.playback.NewPlayer
import purenav.app.testing.CellCopies
import purenav.app.testing.FakePlayer
import purenav.app.testing.PicturesRule
import purenav.app.testing.SurfaceCopies
import purenav.app.testing.capturePixels
import purenav.app.testing.inMemoryDatabase
import purenav.core.data.Access
import purenav.core.data.MediaSource
import purenav.core.data.PermissionStatus
import purenav.core.data.SettingsStore
import purenav.core.db.PureDatabase
import purenav.core.model.MediaWire
import purenav.core.testing.FakeMediaSource
import purenav.core.testing.FakePermissionStatus
import purenav.core.testing.FakeSettingsStore

@HiltAndroidTest
@UninstallModules(DatabaseModule::class, SourceModule::class, PermissionModule::class, SettingsModule::class, PlayerModule::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, shadows = [SurfaceCopies::class, CellCopies::class])
class PlayingFlightTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val pictures = PicturesRule()

    @get:Rule(order = 2)
    val compose = createEmptyComposeRule()

    @BindValue
    val source: MediaSource = FakeMediaSource(listOf(video(1), video(2), video(3)))

    @BindValue
    val permissions: PermissionStatus = FakePermissionStatus(Access.Granted)

    @BindValue
    val settings: SettingsStore = FakeSettingsStore()

    @BindValue
    val database: PureDatabase = inMemoryDatabase()

    private val players = mutableListOf<FakePlayer>()

    @BindValue
    val newPlayer = NewPlayer { FakePlayer().also { players += it } }

    private val player get() = players.last()
    private lateinit var app: ActivityController<MainActivity>
    private var cell = Offset.Unspecified

    @Before
    fun paintTheSurfaces() {
        pictures.painted = { id -> Bitmap.createBitmap(160, 90, Bitmap.Config.ARGB_8888).apply { eraseColor(pictures.colorOf(id)) } }
        CellCopies.color = Color.CYAN
        SurfaceCopies.color = Color.MAGENTA
    }

    @After
    fun emptyTheSurfaces() {
        CellCopies.color = null
        SurfaceCopies.color = null
    }

    @Test
    fun aPlayingVideoGoesOnInThePhotoScreenWithItsFrameOnTheWay() {
        watchVideo3InItsCell()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription(CELL_3).performClick()
        framesUntil({ isThere(PAGE_3) })
        framesUntil({ isThere("Pause") }) { assertEquals(Color.CYAN, colorOf(PAGE_3)) }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertGoesOnWithOnePlayer(volume = 1f)
        val screen = compose.onRoot().capturePixels("playing_opened")
        assertEquals(Color.CYAN, screen.getPixel(screen.width / 2, screen.height * 2 / 5))
    }

    @Test
    fun backInTheGridItGoesOnWithItsFrameOnTheWay() {
        openVideo3()
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { app.get().onBackPressedDispatcher.onBackPressed() }
        framesUntil({ !isThere("Pause") })
        assertFalse(player.playWhenReady)
        framesUntil({ !isThere(PAGE_3) }) {
            val flying = colorOf(PAGE_3)
            val hasLanded = colorAtTheCell() == Color.MAGENTA
            assertTrue(hasLanded || isLastFrame(flying), "${Integer.toHexString(flying)} isn't the last frame")
        }
        assertEquals(Color.MAGENTA, colorAtTheCell())
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertGoesOnWithOnePlayer(volume = 0f)
        assertEquals(Color.MAGENTA, colorAtTheCell())
        compose.runOnUiThread { player.end() }
        compose.waitForIdle()
        assertEquals(pictures.colorOf(3), colorAtTheCell())
    }

    @Test
    fun backInTheMiddleOfTheOpeningGoesOnInTheCell() {
        watchVideo3InItsCell()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription(CELL_3).performClick()
        framesUntil({ isThere(PAGE_3) })
        repeat(5) { nextFrame() }
        compose.mainClock.autoAdvance = true
        goBack()
        assertGoesOnWithOnePlayer(volume = 0f)
    }

    @Test
    fun aCancelledBackSwipeGoesOn() {
        openVideo3()
        val back = app.get().onBackPressedDispatcher
        compose.runOnUiThread {
            back.dispatchOnBackStarted(BackEventCompat(0f, 0f, 0f, BackEventCompat.EDGE_LEFT))
            back.dispatchOnBackProgressed(BackEventCompat(0f, 0f, 0.2f, BackEventCompat.EDGE_LEFT))
        }
        compose.waitForIdle()
        assertFalse(player.playWhenReady)
        compose.runOnUiThread { back.dispatchOnBackCancelled() }
        compose.waitForIdle()
        await("Pause")
        assertGoesOnWithOnePlayer(volume = 1f)
    }

    @Test
    fun theVideoThatWasSwipedToGoesOnInTheGrid() {
        openVideo3()
        compose.onNodeWithContentDescription(PAGE_3).performTouchInput { swipeLeft() }
        await(PAGE_2)
        compose.waitForIdle()
        assertFalse(player.playWhenReady)
        compose.runOnUiThread { player.seekTo(7_000) }
        goBack()
        assertEquals("content://media/external/video/media/2" to true, player.run { address to playWhenReady })
        assertTrue(player.currentPosition >= 7_000)
    }

    @Test
    fun afterTheEndOfAVideoTheGridStartsOver() {
        openVideo3()
        compose.runOnUiThread { player.end() }
        compose.waitForIdle()
        goBack()
        assertTrue(player.playWhenReady)
        assertTrue(player.currentPosition < 42_000)
    }

    @Test
    fun aFlightBetweenSizesHoldsTheVideoAndCarriesItsFrame() {
        watchVideo3InItsCell()
        compose.mainClock.autoAdvance = false
        compose.onNode(hasScrollToIndexAction()).performTouchInput {
            down(0, center + Offset(50f, 0f))
            down(1, center - Offset(50f, 0f))
            moveBy(0, Offset(100f, 0f))
            up(0)
            up(1)
        }
        framesUntil({ !player.playWhenReady })
        assertEquals(Color.CYAN, colorAtTheCell())
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertGoesOnWithOnePlayer(volume = 0f)
    }

    private fun assertGoesOnWithOnePlayer(volume: Float) {
        val now = players.single()
        assertEquals(listOf(VIDEO_3, true, volume, false), now.run { listOf(address, playWhenReady, this.volume, isReleased) })
        assertTrue(now.currentPosition >= 42_000, "it is at ${now.currentPosition} ms")
    }

    private fun watchVideo3InItsCell() {
        app = Robolectric.buildActivity(MainActivity::class.java, Intent(ApplicationProvider.getApplicationContext(), MainActivity::class.java)).setup()
        await(CELL_3)
        compose.waitForIdle()
        cell = compose.onNodeWithContentDescription(CELL_3).fetchSemanticsNode().boundsInRoot.center
        compose.runOnUiThread {
            player.seekTo(42_000)
            player.renderFirstFrame()
        }
        compose.waitForIdle()
    }

    private fun openVideo3() {
        watchVideo3InItsCell()
        compose.onNodeWithContentDescription(CELL_3).performClick()
        await("Pause")
        compose.waitForIdle()
        compose.runOnUiThread { player.renderFirstFrame() }
        compose.waitForIdle()
    }

    private fun goBack() {
        compose.runOnUiThread { app.get().onBackPressedDispatcher.onBackPressed() }
        await(CELL_3)
        compose.waitForIdle()
    }

    private fun isThere(description: String) = compose.onAllNodes(hasContentDescription(description)).fetchSemanticsNodes().isNotEmpty()

    private fun framesUntil(isOver: () -> Boolean, seen: () -> Unit = {}) {
        repeat(LONGER_THAN_A_FLIGHT) {
            if (isOver()) return
            seen()
            nextFrame()
        }
        throw AssertionError("It takes longer than a flight")
    }

    private fun nextFrame() {
        compose.mainClock.advanceTimeByFrame()
        compose.waitForIdle()
    }

    private fun colorOf(description: String): Int {
        val center = compose.onNodeWithContentDescription(description).fetchSemanticsNode().boundsInRoot.center
        return compose.onRoot().capturePixels("playing_flight").getPixel(center.x.toInt(), center.y.toInt())
    }

    private fun isLastFrame(color: Int) = Color.red(color) > ALMOST_FULL && Color.green(color) < BARELY_ANY

    private fun colorAtTheCell(): Int = compose.onRoot().capturePixels("playing_cell").getPixel(cell.x.toInt(), cell.y.toInt())

    private fun await(description: String) {
        compose.waitUntil(5_000) { isThere(description) }
    }

    private fun video(id: Long) = MediaWire(id, "content://media/external/video/media/$id", 160, 90, 0, id, "video/mp4", null, lengthMs = 65_000)

    private companion object {
        const val LONGER_THAN_A_FLIGHT = 100
        const val ALMOST_FULL = 240
        const val BARELY_ANY = 15
        const val VIDEO_3 = "content://media/external/video/media/3"
        const val CELL_3 = "Video 3, 1 minute, 5 seconds"
        const val PAGE_2 = "Video 2, 160 × 90"
        const val PAGE_3 = "Video 3, 160 × 90"
    }
}
