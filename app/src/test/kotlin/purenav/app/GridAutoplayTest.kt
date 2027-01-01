package purenav.app

import android.content.Intent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.assertTouchWidthIsEqualTo
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ApplicationProvider
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import dagger.hilt.android.testing.UninstallModules
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import purenav.app.di.DatabaseModule
import purenav.app.di.PermissionModule
import purenav.app.di.PlayerModule
import purenav.app.di.SettingsModule
import purenav.app.di.SourceModule
import purenav.app.playback.NewPlayer
import purenav.app.testing.FakePlayer
import purenav.app.testing.PicturesRule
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
@Config(application = HiltTestApplication::class)
class GridAutoplayTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val pictures = PicturesRule()

    @get:Rule(order = 2)
    val compose = createEmptyComposeRule()

    @BindValue
    val source: MediaSource = FakeMediaSource((1L..100L).map { if (it in VIDEOS) video(it) else photo(it) })

    @BindValue
    val permissions: PermissionStatus = FakePermissionStatus(Access.Granted)

    @BindValue
    val settings: SettingsStore = FakeSettingsStore()

    @BindValue
    val database: PureDatabase = inMemoryDatabase()

    private val players = mutableListOf<FakePlayer>()

    @BindValue
    val newPlayer = NewPlayer { FakePlayer().also { players += it } }

    @Test
    fun visibleVideosPlaySilentlyInTurnWithOnePlayer() {
        open()
        assertPlays(99)
        assertEquals(0f to false, players.single().run { volume to silencesOthers })
        end()
        assertPlays(98)
        end()
        assertPlays(99)
        assertEquals(1, players.size)
    }

    @Test
    fun unmutedTheNextVideoAndThePhotoScreenAreHeardToo() {
        open()
        compose.onNodeWithContentDescription("Unmute").assertTouchHeightIsEqualTo(48.dp).assertTouchWidthIsEqualTo(48.dp).performClick()
        compose.waitForIdle()
        assertEquals(1f to true, players.single().run { volume to silencesOthers })
        end()
        assertPlays(98)
        assertEquals(1f, players.single().volume)
        compose.onNodeWithContentDescription("Video 98, 1 minute, 5 seconds").performClick()
        await("Video 98, 160 × 90")
        await("Mute")
        assertEquals(1f, players.single().volume)
    }

    @Test
    fun withoutHeadphonesOrTheRightToBeHeardAnUnmutedVideoGoesOnSilently() {
        open()
        for (lose in listOf(FakePlayer::losesHeadphones, FakePlayer::losesFocus)) {
            compose.onNodeWithContentDescription("Unmute").performClick()
            compose.waitForIdle()
            compose.runOnUiThread { lose(players.single()) }
            compose.waitForIdle()
            assertPlays(99)
            assertEquals(0f to false, players.single().run { volume to silencesOthers })
        }
    }

    @Test
    fun aVideoThatIsBackInSightGoesOnBeforeTheOneAboveIt() {
        open()
        end()
        assertPlays(98)
        players.single().seekToOnTheMainThread(42_000)
        scrollTo(50)
        compose.mainClock.advanceTimeBy(1_100)
        compose.waitForIdle()
        assertTrue(players.last().isReleased)
        scrollTo(0)
        compose.waitForIdle()
        assertPlays(98)
        assertEquals(42, players.last().currentPosition / 1_000)
    }

    @Test
    fun aQuickLookElsewhereDoesNotStopTheVideo() {
        open()
        players.single().seekToOnTheMainThread(42_000)
        compose.mainClock.autoAdvance = false
        scrollTo(60)
        compose.mainClock.advanceTimeBy(900)
        assertPlays(99)
        scrollTo(0)
        compose.mainClock.advanceTimeBy(5_000)
        assertPlays(99)
        assertEquals(42, players.single().currentPosition / 1_000)
    }

    @Test
    fun aVideoLeftBehindStopsAndTheOneInSightPlays() {
        open()
        scrollTo(80)
        compose.mainClock.advanceTimeBy(1_100)
        compose.waitForIdle()
        assertPlays(15)
    }

    @Test
    fun backAtTheTopTheTopVideoStarts() {
        open()
        scrollTo(80)
        compose.mainClock.advanceTimeBy(1_100)
        compose.waitForIdle()
        assertPlays(15)
        scrollTo(0)
        compose.mainClock.advanceTimeBy(1_100)
        compose.waitForIdle()
        assertPlays(99)
    }

    @Test
    fun aTopVideoUnderTheStatusBarStartsOnceTwoThirdsOfItAreFree() {
        val app = open()
        val bar = WindowInsetsCompat.Builder().setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, 50, 0, 0)).build()
        compose.runOnUiThread { ViewCompat.dispatchApplyWindowInsets(app.get().window.decorView, bar) }
        scrollTo(80)
        compose.mainClock.advanceTimeBy(1_100)
        compose.waitForIdle()
        assertPlays(15)
        compose.mainClock.autoAdvance = false
        scrollTo(0)
        scrollBy(50f)
        compose.mainClock.autoAdvance = true
        compose.mainClock.advanceTimeBy(1_100)
        compose.waitForIdle()
        assertTrue(players.last().isReleased)
        scrollBy(-25f)
        compose.waitForIdle()
        assertPlays(99)
    }

    @Test
    fun aVideoThatCouldNotBePlayedGetsAnotherChanceAfterAPhoto() {
        val app = open()
        compose.runOnUiThread { players.single().fail() }
        compose.waitForIdle()
        assertPlays(98)
        compose.onNodeWithContentDescription("Photo 100").performClick()
        await("Photo 100, 100 × 100")
        compose.waitForIdle()
        compose.runOnUiThread { app.get().onBackPressedDispatcher.onBackPressed() }
        await("Photo 100")
        compose.waitForIdle()
        assertPlays(98)
        end()
        assertPlays(99)
    }

    @Test
    fun aPhotoPausesTheGridAndBackGoesOn() {
        val app = open()
        players.single().seekToOnTheMainThread(42_000)
        compose.onNodeWithContentDescription("Photo 100").performClick()
        await("Photo 100, 100 × 100")
        compose.waitForIdle()
        assertTrue(players.all { it.isReleased })
        compose.runOnUiThread { app.get().onBackPressedDispatcher.onBackPressed() }
        await("Photo 100")
        compose.waitForIdle()
        assertPlays(99)
        assertEquals(42, players.last().currentPosition / 1_000)
    }

    @Test
    fun inTheBackgroundNoPlayerIsHeld() {
        val app = open()
        app.pause().stop()
        compose.waitForIdle()
        assertTrue(players.single().isReleased)
        app.restart().start().resume()
        compose.waitForIdle()
        assertPlays(99)
    }

    @Test
    fun turningThePhoneKeepsItPlaying() {
        val app = open()
        app.recreate()
        await("Video 99, 1 minute, 5 seconds")
        compose.waitForIdle()
        assertPlays(99)
        assertEquals(1, players.size)
    }

    @Test
    fun theMenuSwitchesItOff() {
        open()
        compose.onNodeWithContentDescription("Menu").performClick()
        compose.onNodeWithText("Off").performClick()
        compose.waitForIdle()
        assertTrue(players.single().isReleased)
    }

    @Test
    fun aDamagedVideoIsSkipped() {
        open()
        compose.runOnUiThread { players.single().fail() }
        compose.waitForIdle()
        assertPlays(98)
        end()
        assertPlays(98)
    }

    @Test
    fun withoutAccessNothingPlays() {
        open()
        (permissions as FakePermissionStatus).set(Access.NeedsPermission)
        compose.waitUntil(5_000) { players.single().isReleased }
    }

    @Test
    fun headphonesPulledOutDoNotPauseASilentVideo() {
        open()
        compose.runOnUiThread { players.single().losesHeadphones() }
        compose.waitForIdle()
        assertPlays(99)
    }

    private fun assertPlays(video: Long) =
        assertEquals("content://media/external/video/media/$video" to true, players.last().run { address to (playWhenReady && !isReleased) })

    private fun end() {
        compose.runOnUiThread { players.last().end() }
        compose.waitForIdle()
    }

    private fun scrollTo(index: Int) {
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(index)
    }

    private fun scrollBy(pixels: Float) {
        compose.onNode(hasScrollToIndexAction()).performSemanticsAction(SemanticsActions.ScrollBy) { scroll -> assertTrue(scroll(0f, pixels)) }
    }

    private fun FakePlayer.seekToOnTheMainThread(positionMs: Long) = compose.runOnUiThread { seekTo(positionMs) }

    private fun open(): ActivityController<MainActivity> {
        val app = Robolectric.buildActivity(MainActivity::class.java, Intent(ApplicationProvider.getApplicationContext(), MainActivity::class.java)).setup()
        await("Video 99, 1 minute, 5 seconds")
        compose.waitForIdle()
        return app
    }

    private fun await(description: String) {
        compose.waitUntil(5_000) { compose.onAllNodes(hasContentDescription(description)).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun photo(id: Long) = MediaWire(id, "content://media/external/images/media/$id", 100, 100, 0, id, "image/jpeg", null)

    private fun video(id: Long) = MediaWire(id, "content://media/external/video/media/$id", 160, 90, 0, id, "video/mp4", null, lengthMs = 65_000)

    private companion object {
        val VIDEOS = setOf(99L, 98L, 15L)
    }
}
