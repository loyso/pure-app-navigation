package purenav.app.gallery

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import kotlin.test.Test
import kotlin.test.assertEquals
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import purenav.core.data.Access

@RunWith(RobolectricTestRunner::class)
class VideoLengthTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theMarkCountsWholeSeconds() {
        assertEquals(listOf("00:01", "00:05", "01:05", "1:02:05"), listOf(300L, 5_900L, 65_000L, 3_725_000L).map { video(1, it).shownLength() })
        assertEquals(null, video(1, 0).shownLength())
    }

    @Test
    fun theCellSaysTheLengthInWords() {
        show()
        compose.onNodeWithContentDescription("Video 1, 1 minute, 5 seconds").assertIsDisplayed()
        compose.onNodeWithContentDescription("Video 2").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ru")
    fun theCellSaysTheLengthInRussian() {
        show()
        compose.onNodeWithContentDescription("Видео 1, 1 минута 5 секунд").assertIsDisplayed()
    }

    private fun show() = compose.setContent {
        GridContent(GridUiState(Access.Granted, GridPhotos.Ready(listOf(video(1, 65_000), video(2, 0)))), onRequestAccess = {}, onOpenSettings = {}, onTryAgain = {}, onOpenViewer = {})
    }
}
