package purenav.app.viewer

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import kotlin.test.Test
import kotlin.test.assertEquals
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import purenav.core.data.AccessDialog
import purenav.core.data.IndexFailure
import purenav.core.model.MediaData
import purenav.core.model.MediaId

@RunWith(RobolectricTestRunner::class)
class ViewerContentTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun loadingSaysSo() {
        compose.setContent { ViewerContent(ViewerUiState.Loading, onRequestAccess = {}, onOpenSettings = {}, onTryAgain = {}, onPictureFailed = {}) }
        compose.onNodeWithText("Loading photo").assertIsDisplayed()
    }

    @Test
    fun readyShowsThePhotoAndItsSize() {
        compose.setContent { ViewerContent(ViewerUiState.Ready(MediaData(MediaId(5), "content://media/external/images/media/5", 640, 480, 0)), onRequestAccess = {}, onOpenSettings = {}, onTryAgain = {}, onPictureFailed = {}) }
        compose.onNodeWithContentDescription("Photo 5, 640 × 480").assertIsDisplayed()
    }

    @Test
    fun needsAccessAsksForItAndTheButtonRequestsIt() {
        var asked = 0
        compose.setContent { ViewerContent(ViewerUiState.NeedsAccess(AccessDialog.Expected), onRequestAccess = { asked++ }, onOpenSettings = {}, onTryAgain = {}, onPictureFailed = {}) }
        compose.onNodeWithText("Allow access to show this photo").assertIsDisplayed()
        compose.onNodeWithText("Allow access").performClick()
        assertEquals(1, asked)
    }

    @Test
    fun notAmongPickedNamesBothReasonsAndOffersToPickMore() {
        var asked = 0
        compose.setContent { ViewerContent(ViewerUiState.NotAmongPicked, onRequestAccess = { asked++ }, onOpenSettings = {}, onTryAgain = {}, onPictureFailed = {}) }
        compose.onNodeWithText("This photo was deleted, or you haven't allowed the app to see it").assertIsDisplayed()
        compose.onNodeWithText("Pick more").performClick()
        assertEquals(1, asked)
    }

    @Test
    fun anUnreadableGalleryOffersToTryAgain() {
        var tries = 0
        compose.setContent { ViewerContent(ViewerUiState.Failed(IndexFailure.Reading), onRequestAccess = {}, onOpenSettings = {}, onTryAgain = { tries++ }, onPictureFailed = {}) }
        compose.onNodeWithText("Couldn't read your gallery").assertIsDisplayed()
        compose.onNodeWithText("Try again").performClick()
        assertEquals(1, tries)
    }

    @Test
    fun anUnstorableGalleryOffersToTryAgain() {
        var tries = 0
        compose.setContent { ViewerContent(ViewerUiState.Failed(IndexFailure.Storing), onRequestAccess = {}, onOpenSettings = {}, onTryAgain = { tries++ }, onPictureFailed = {}) }
        compose.onNodeWithText("Couldn't save your list of photos. Your storage may be full").assertIsDisplayed()
        compose.onNodeWithText("Try again").performClick()
        assertEquals(1, tries)
    }

    @Test
    fun unopenableSaysSo() {
        compose.setContent { ViewerContent(ViewerUiState.Unopenable, onRequestAccess = {}, onOpenSettings = {}, onTryAgain = {}, onPictureFailed = {}) }
        compose.onNodeWithText("Couldn't open this photo").assertIsDisplayed()
    }

    @Test
    fun notFoundSaysThePhotoIsGone() {
        compose.setContent { ViewerContent(ViewerUiState.NotFound, onRequestAccess = {}, onOpenSettings = {}, onTryAgain = {}, onPictureFailed = {}) }
        compose.onNodeWithText("This photo is no longer in your gallery").assertIsDisplayed()
    }
}
