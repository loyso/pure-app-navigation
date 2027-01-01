package purenav.app

import android.graphics.Color
import androidx.activity.BackEventCompat
import androidx.compose.material3.MotionScheme
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import dagger.hilt.android.testing.UninstallModules
import kotlin.test.Test
import kotlin.test.assertEquals
import org.junit.After
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import purenav.app.di.DatabaseModule
import purenav.app.di.PermissionModule
import purenav.app.di.PlayerModule
import purenav.app.di.SettingsModule
import purenav.app.di.SourceModule
import purenav.app.playback.NewPlayer
import purenav.app.testing.FakePlayer
import purenav.app.testing.PicturesRule
import purenav.app.testing.SurfaceCopies
import purenav.app.testing.capturePixels
import purenav.app.testing.inMemoryDatabase
import purenav.app.transition.flightTime
import purenav.core.data.Access
import purenav.core.data.MediaSource
import purenav.core.data.PermissionStatus
import purenav.core.data.Settings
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
@Config(application = HiltTestApplication::class, shadows = [SurfaceCopies::class])
class VideoFlightTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val pictures = PicturesRule()

    @get:Rule(order = 2)
    val compose = createAndroidComposeRule<MainActivity>()

    @BindValue
    val source: MediaSource = FakeMediaSource(listOf(video(1), video(2)))

    @BindValue
    val permissions: PermissionStatus = FakePermissionStatus(Access.Granted)

    @BindValue
    val settings: SettingsStore = FakeSettingsStore(Settings(autoplay = false))

    @BindValue
    val database: PureDatabase = inMemoryDatabase()

    private val player = FakePlayer()

    @BindValue
    val newPlayer = NewPlayer { player }

    private val firstFrame get() = pictures.colorOf(2)

    @After
    fun emptyTheSurface() {
        SurfaceCopies.color = null
    }

    @Test
    fun goingBackStartsWithTheFrameOnTheScreenAndEndsWithTheFirstOne() {
        val cell = watchVideo2()
        SurfaceCopies.color = Color.MAGENTA
        compose.mainClock.autoAdvance = false
        pressBack()
        val seen = List(FRAMES_OF_A_FLIGHT - 2) { colorOfVideo2().also { nextFrame() } }
        assertEquals(Color.MAGENTA, seen.first(), "in $seen")
        val shareOfTheFirstFrame = seen.map { Color.green(it) }
        assertEquals(shareOfTheFirstFrame.sorted(), shareOfTheFirstFrame)
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertEquals(firstFrame, compose.onRoot().capturePixels("video_landed").getPixel(cell.x.toInt(), cell.y.toInt()))
    }

    @Test
    fun withoutACopyTheFirstFrameFlies() {
        watchVideo2()
        compose.mainClock.autoAdvance = false
        pressBack()
        assertEquals(firstFrame, colorOfVideo2())
    }

    @Test
    fun aBackSwipeThatIsCancelledKeepsTheFrameUntilTheVideoShowsAgain() {
        watchVideo2()
        SurfaceCopies.color = Color.MAGENTA
        val back = compose.activity.onBackPressedDispatcher
        compose.runOnUiThread {
            back.dispatchOnBackStarted(BackEventCompat(0f, 0f, 0f, BackEventCompat.EDGE_LEFT))
            back.dispatchOnBackProgressed(BackEventCompat(0f, 0f, 0.2f, BackEventCompat.EDGE_LEFT))
        }
        compose.waitForIdle()
        compose.runOnUiThread { back.dispatchOnBackCancelled() }
        compose.waitForIdle()
        await("Play")
        compose.waitForIdle()
        val screen = compose.onRoot().capturePixels("video_cancelled")
        assertEquals(Color.MAGENTA, screen.getPixel(screen.width / 2, screen.height * 2 / 5))
    }

    private fun watchVideo2(): Offset {
        await(CELL_2)
        val cell = compose.onNodeWithContentDescription(CELL_2).fetchSemanticsNode().boundsInRoot.center
        compose.onNodeWithContentDescription(CELL_2).performClick()
        await("Play")
        compose.runOnUiThread { player.renderFirstFrame() }
        compose.waitForIdle()
        return cell
    }

    private fun pressBack() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        while (compose.onAllNodes(hasContentDescription("Play")).fetchSemanticsNodes().isNotEmpty()) nextFrame()
    }

    private fun nextFrame() {
        compose.mainClock.advanceTimeByFrame()
        compose.waitForIdle()
    }

    private fun colorOfVideo2(): Int {
        val center = compose.onNodeWithContentDescription(VIDEO_2).fetchSemanticsNode().boundsInRoot.center
        return compose.onRoot().capturePixels("video_back").getPixel(center.x.toInt(), center.y.toInt())
    }

    private fun await(description: String) {
        compose.waitUntil(5_000) { compose.onAllNodes(hasContentDescription(description)).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun video(id: Long) = MediaWire(id, "content://media/external/video/media/$id", 160, 90, 0, id, "video/mp4", null, lengthMs = 65_000)

    private companion object {
        const val MILLIS_OF_A_FRAME = 16
        val FRAMES_OF_A_FLIGHT = MotionScheme.expressive().flightTime().inWholeMilliseconds.toInt() / MILLIS_OF_A_FRAME
        const val CELL_2 = "Video 2, 1 minute, 5 seconds"
        const val VIDEO_2 = "Video 2, 160 × 90"
    }
}
