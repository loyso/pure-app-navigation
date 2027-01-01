package purenav.app.viewer

import android.view.accessibility.AccessibilityManager
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.media3.common.MediaItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import purenav.app.testing.FakePlayer
import purenav.app.testing.captureScreenshot
import purenav.app.ui.PureTheme

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp-xhdpi")
class VideoPlayerTest {
    @get:Rule
    val compose = createComposeRule()

    private val player = FakePlayer()

    @Test
    fun paused() = screenshot("paused")

    @Test
    @Config(qualifiers = "+night")
    fun pausedAtNight() = screenshot("pausedAtNight")

    @Test
    fun muted() {
        player.mute()
        screenshot("muted")
    }

    @Test
    @Config(qualifiers = "ru-w360dp-h640dp-xhdpi")
    fun aDamagedVideoSaysSoInRussian() {
        player.fail()
        screenshot("damaged")
    }

    @Test
    fun thePictureStaysUntilTheFirstFrame() {
        show()
        compose.onNodeWithText("first frame").assertIsDisplayed()
        compose.runOnUiThread { player.renderFirstFrame() }
        compose.waitForIdle()
        compose.onNodeWithText("first frame").assertDoesNotExist()
    }

    @Test
    fun controlsLeaveWhilePlayingAndATapBringsThemBack() {
        show()
        play()
        assertEquals(true, player.playWhenReady)
        passes(seconds = 2)
        compose.onNodeWithContentDescription("Pause").assertIsDisplayed()
        passes(seconds = 2)
        compose.onNodeWithContentDescription("Pause").assertDoesNotExist()
        compose.onNodeWithTag(PLAYER).performClick()
        compose.onNodeWithContentDescription("Pause").assertIsDisplayed()
    }

    @Test
    fun controlsStayUnderAFinger() {
        show()
        play()
        compose.onNodeWithTag(PLAYER).performTouchInput { down(centerLeft) }
        passes(seconds = 10)
        compose.onNodeWithContentDescription("Pause").assertIsDisplayed()
    }

    @Test
    fun controlsStayForAScreenReader() {
        shadowOf(RuntimeEnvironment.getApplication().getSystemService(AccessibilityManager::class.java)).setTouchExplorationEnabled(true)
        show()
        play()
        passes(seconds = 10)
        compose.onNodeWithContentDescription("Pause").assertIsDisplayed()
    }

    @Test
    fun controlsComeBackAtTheEnd() {
        show()
        play()
        passes(seconds = 4)
        compose.runOnUiThread { player.end() }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Play").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ar-rXB-w360dp-h640dp-xhdpi")
    fun timeRunsFromLeftToRightInEveryLanguage() {
        show()
        val (position, length) = compose.onAllNodes(hasText(":", substring = true), useUnmergedTree = true).run { get(0) to get(1) }
        assertTrue(position.getBoundsInRoot().left < length.getBoundsInRoot().left)
    }

    private fun play() {
        compose.onNodeWithContentDescription("Play").performClick()
        compose.waitForIdle()
    }

    private fun passes(seconds: Int) {
        compose.mainClock.advanceTimeBy(seconds * 1_000L)
        compose.waitForIdle()
    }

    private fun screenshot(name: String) {
        show()
        compose.onRoot().captureScreenshot("VideoPlayer_$name")
    }

    private fun show() {
        player.setMediaItem(MediaItem.fromUri("content://media/external/video/media/1"))
        if (player.playerError == null) player.prepare()
        compose.setContent { PureTheme { VideoPlayer(player, onSwitchSound = {}, Modifier.testTag(PLAYER)) { Text("first frame") } } }
    }

    private companion object {
        const val PLAYER = "player"
    }
}
