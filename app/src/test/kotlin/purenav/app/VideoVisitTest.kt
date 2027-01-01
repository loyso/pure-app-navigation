package purenav.app

import android.content.Intent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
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
@Config(application = HiltTestApplication::class)
class VideoVisitTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val pictures = PicturesRule()

    @get:Rule(order = 2)
    val compose = createEmptyComposeRule()

    @BindValue
    val source: MediaSource = FakeMediaSource(listOf(photo(1), video(2), video(3), photo(4)))

    @BindValue
    val permissions: PermissionStatus = FakePermissionStatus(Access.Granted)

    @BindValue
    val settings: SettingsStore = FakeSettingsStore(Settings(autoplay = false))

    @BindValue
    val database: PureDatabase = inMemoryDatabase()

    private val players = mutableListOf<FakePlayer>()

    @BindValue
    val newPlayer = NewPlayer { FakePlayer().also { players += it } }

    @Test
    fun aVideoPlaysOnlyAfterATapOnPlay() {
        onVideo3()
        assertFalse(players.single().playWhenReady)
        compose.onNodeWithContentDescription("Play").performClick()
        assertTrue(players.single().playWhenReady)
    }

    @Test
    fun aPhotoGetsNoPlayer() {
        open("Photo 4", "Photo 4, 100 × 100")
        compose.onNodeWithContentDescription("Play").assertDoesNotExist()
        assertEquals(0, players.size)
    }

    @Test
    fun oneVideoAtATimeHoldsAPlayer() {
        onVideo3()
        compose.onNodeWithContentDescription("Play").performClick()
        compose.onNodeWithContentDescription(VIDEO_3).performTouchInput { swipeLeft() }
        await(VIDEO_2)
        compose.waitForIdle()
        compose.onNodeWithContentDescription(VIDEO_2).assertIsDisplayed()
        assertEquals(listOf(true, false), players.map { it.isReleased })
        assertFalse(players.last().playWhenReady)
        compose.onNodeWithContentDescription(VIDEO_2).performTouchInput { swipeLeft() }
        await("Photo 1, 100 × 100")
        compose.waitForIdle()
        assertEquals(listOf(true, true), players.map { it.isReleased })
    }

    @Test
    fun goingBackPausesAtOnceAndReleasesAfterTheFlight() {
        val app = onVideo3()
        compose.onNodeWithContentDescription("Play").performClick()
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { app.get().onBackPressedDispatcher.onBackPressed() }
        repeat(FRAMES_TO_LEAVE) { compose.mainClock.advanceTimeByFrame() }
        assertEquals(false to false, players.single().run { playWhenReady to isReleased })
        compose.onNodeWithContentDescription("Pause").assertDoesNotExist()
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertTrue(players.single().isReleased)
    }

    @Test
    fun muteHoldsForTheNextVideoAndTheNextVisit() {
        val app = onVideo3()
        compose.onNodeWithContentDescription("Mute").performClick()
        compose.onNodeWithContentDescription(VIDEO_3).performTouchInput { swipeLeft() }
        await(VIDEO_2)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Unmute").assertIsDisplayed()
        compose.runOnUiThread { app.get().onBackPressedDispatcher.onBackPressed() }
        await("Video 3, 1 minute, 5 seconds")
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Video 3, 1 minute, 5 seconds").performClick()
        await("Unmute")
        assertEquals(0f, players.last().volume)
    }

    @Test
    fun turningThePhoneKeepsItPlaying() {
        val app = onVideo3()
        compose.onNodeWithContentDescription("Play").performClick()
        app.recreate()
        await(VIDEO_3)
        compose.waitForIdle()
        assertEquals(true to false, players.single().run { playWhenReady to isReleased })
    }

    @Test
    fun leavingTheAppReleasesAndComingBackIsPausedAtTheSamePlace() {
        val app = onVideo3()
        compose.onNodeWithContentDescription("Play").performClick()
        compose.runOnUiThread { players.single().seekTo(42_000) }
        app.pause().stop()
        compose.waitForIdle()
        assertTrue(players.single().isReleased)
        app.restart().start().resume()
        compose.waitForIdle()
        assertEquals(2, players.size)
        assertEquals(false to 42_000L, players.last().run { playWhenReady to currentPosition })
    }

    @Test
    fun withoutAccessTheVideoStops() {
        onVideo3()
        compose.onNodeWithContentDescription("Play").performClick()
        (permissions as FakePermissionStatus).set(Access.NeedsPermission)
        compose.waitUntil(5_000) { players.single().isReleased }
    }

    @Test
    fun aScreenReaderFindsTheVideoOnceWithItsSteps() {
        onVideo3()
        compose.onAllNodesWithContentDescription(VIDEO_3).assertCountEquals(1)
        val steps = compose.onNodeWithContentDescription(VIDEO_3).fetchSemanticsNode().config[SemanticsActions.CustomActions]
        assertEquals(listOf("Next", "Previous"), steps.map { it.label })
    }

    @Test
    fun aVideoWhoseFirstFrameCannotBeReadStillGetsAPlayer() {
        pictures.damaged = setOf(3)
        onVideo3()
        compose.onNodeWithContentDescription("Play").assertIsDisplayed()
    }

    private fun onVideo3() = open("Video 3, 1 minute, 5 seconds", VIDEO_3)

    private fun open(cell: String, page: String): ActivityController<MainActivity> {
        val app = Robolectric.buildActivity(MainActivity::class.java, Intent(ApplicationProvider.getApplicationContext(), MainActivity::class.java)).setup()
        await(cell)
        compose.onNodeWithContentDescription(cell).performClick()
        await(page)
        compose.waitForIdle()
        return app
    }

    private fun await(description: String) {
        compose.waitUntil(5_000) { compose.onAllNodes(hasContentDescription(description)).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun photo(id: Long) = MediaWire(id, "content://media/external/images/media/$id", 100, 100, 0, id, "image/jpeg", null)

    private fun video(id: Long) = MediaWire(id, "content://media/external/video/media/$id", 160, 90, 0, id, "video/mp4", null, lengthMs = 65_000)

    private companion object {
        const val VIDEO_2 = "Video 2, 160 × 90"
        const val VIDEO_3 = "Video 3, 160 × 90"
        const val FRAMES_TO_LEAVE = 4
    }
}
