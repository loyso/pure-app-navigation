package purenav.app.gallery

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import purenav.app.insets.LocalSafeArea
import purenav.app.ui.Spacing
import purenav.core.data.Access
import purenav.core.data.IndexFailure
import purenav.core.model.MediaId

@RunWith(RobolectricTestRunner::class)
class GridContentTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun loadingSaysSo() {
        show(GridUiState(Access.Granted, GridPhotos.Loading))
        compose.onNodeWithText("Loading photos").assertIsDisplayed()
    }

    @Test
    fun startingSaysNothingYet() {
        show(GridUiState(Access.Granted, GridPhotos.Starting))
        compose.onNodeWithText("", substring = true).assertDoesNotExist()
    }

    @Test
    fun anUnreadableGalleryOffersToTryAgain() {
        var tries = 0
        show(GridUiState(Access.Granted, GridPhotos.Failed(IndexFailure.Reading)), onTryAgain = { tries++ })
        compose.onNodeWithText("Couldn't read your gallery").assertIsDisplayed()
        compose.onNodeWithText("Try again").performClick()
        assertEquals(1, tries)
    }

    @Test
    fun anUnstorableGalleryOffersToTryAgain() {
        var tries = 0
        show(GridUiState(Access.Granted, GridPhotos.Failed(IndexFailure.Storing)), onTryAgain = { tries++ })
        compose.onNodeWithText("Couldn't save your list of photos. Your storage may be full").assertIsDisplayed()
        compose.onNodeWithText("Try again").performClick()
        assertEquals(1, tries)
    }

    @Test
    fun withoutAccessTheButtonAsksForIt() {
        var asked = 0
        show(GridUiState(Access.NeedsPermission, GridPhotos.Ready(emptyList())), onRequestAccess = { asked++ })
        compose.onNodeWithText("Allow access").performClick()
        assertEquals(1, asked)
    }

    @Test
    fun partialAccessShowsThePhotosAndOffersMore() {
        var asked = 0
        show(GridUiState(Access.Partial, GridPhotos.Ready(photos(7))), onRequestAccess = { asked++ })
        compose.onNodeWithContentDescription("Photo 7").assertIsDisplayed()
        compose.onNodeWithText("Pick more").performClick()
        assertEquals(1, asked)
    }

    @Test
    fun grantedWithNoPhotosSaysSo() {
        show(GridUiState(Access.Granted, GridPhotos.Ready(emptyList())))
        compose.onNodeWithText("No photos yet").assertIsDisplayed()
    }

    @Test
    fun tappingAPhotoOpensThatPhoto() {
        var opened: MediaId? = null
        show(GridUiState(Access.Granted, GridPhotos.Ready(photos(7, 8))), onOpenViewer = { opened = it })
        compose.onNodeWithContentDescription("Photo 8").performClick()
        assertEquals(MediaId(8), opened)
    }

    @Test
    fun theMenuButtonIsThereWithPhotos() {
        show(GridUiState(Access.Partial, GridPhotos.Ready(photos(7))))
        compose.onNodeWithContentDescription("Menu").assertIsDisplayed()
    }

    @Test
    fun theMenuButtonIsAtTheBottomEndEvenUnderASinglePhoto() {
        show(GridUiState(Access.Granted, GridPhotos.Ready(photos(7))))
        val screen = compose.onRoot().getBoundsInRoot()
        val button = compose.onNodeWithContentDescription("Menu").getBoundsInRoot()
        assertEquals(screen.right - Spacing.screenMargin, button.right)
        assertEquals(screen.bottom - Spacing.screenMargin, button.bottom)
    }

    @Test
    fun withoutPhotosThereIsNoMenuButton() {
        var state by mutableStateOf(GridUiState(Access.Granted, GridPhotos.Starting))
        compose.setContent { GridContent(state, onRequestAccess = {}, onOpenSettings = {}, onTryAgain = {}, onOpenViewer = {}) }
        val empty = GridPhotos.Ready(emptyList())
        val withoutPhotos = listOf(GridPhotos.Starting, GridPhotos.Loading, GridPhotos.Failed(IndexFailure.Reading), GridPhotos.Failed(IndexFailure.Storing), empty).map { GridUiState(Access.Granted, it) }
        for (next in withoutPhotos + GridUiState(Access.Partial, empty) + GridUiState(Access.NeedsPermission, GridPhotos.Ready(photos(7)))) {
            state = next
            compose.waitForIdle()
            compose.onNodeWithContentDescription("Menu").assertDoesNotExist()
        }
    }

    @Test
    fun theLastRowClearsTheMenuButton() {
        compose.setContent {
            CompositionLocalProvider(LocalSafeArea provides WindowInsets(top = 40.dp, bottom = 48.dp)) {
                GridContent(GridUiState(Access.Granted, GridPhotos.Ready(photos(*LongArray(60) { it + 1L }))), onRequestAccess = {}, onOpenSettings = {}, onTryAgain = {}, onOpenViewer = {})
            }
        }
        compose.onNode(hasScrollAction()).performScrollToIndex(60)
        val lastRow = compose.onNodeWithContentDescription("Photo 60").getBoundsInRoot()
        val button = compose.onNodeWithContentDescription("Menu").getBoundsInRoot()
        assertTrue(lastRow.bottom <= button.top, "last row ends at ${lastRow.bottom}, the button starts at ${button.top}")
    }

    private fun show(
        state: GridUiState,
        onRequestAccess: () -> Unit = {},
        onTryAgain: () -> Unit = {},
        onOpenViewer: (MediaId) -> Unit = {},
    ) {
        compose.setContent { GridContent(state, onRequestAccess, onOpenSettings = {}, onTryAgain, onOpenViewer) }
    }
}
