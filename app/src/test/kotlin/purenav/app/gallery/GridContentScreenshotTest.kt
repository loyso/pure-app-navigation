package purenav.app.gallery

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import purenav.app.insets.LocalSafeArea
import purenav.app.testing.WithFakePhotos
import purenav.app.testing.captureScreenshot
import purenav.app.ui.PureTheme
import purenav.core.data.Access
import purenav.core.data.AccessDialog
import purenav.core.data.IndexFailure
import purenav.core.model.ThumbnailSize

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp-xhdpi")
class GridContentScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun loading() = capture("loading", GridUiState(Access.Granted, GridPhotos.Loading))

    @Test
    fun needsAccess() = capture("needsAccess", GridUiState(Access.NeedsPermission, GridPhotos.Ready(emptyList())))

    @Test
    fun needsAccessDoubtful() = capture("needsAccessDoubtful", GridUiState(Access.NeedsPermission, GridPhotos.Ready(emptyList()), AccessDialog.Doubtful))

    @Test
    fun partial() = capture("partial", GridUiState(Access.Partial, GridPhotos.Ready(photos(1, 2))))

    @Test
    fun noPhotos() = capture("noPhotos", GridUiState(Access.Granted, GridPhotos.Ready(emptyList())))

    @Test
    fun unreadable() = capture("unreadable", GridUiState(Access.Granted, GridPhotos.Failed(IndexFailure.Reading)))

    @Test
    @Config(qualifiers = "+night")
    fun unreadableAtNight() = capture("unreadableAtNight", GridUiState(Access.Granted, GridPhotos.Failed(IndexFailure.Reading)))

    @Test
    fun unstorable() = capture("unstorable", GridUiState(Access.Granted, GridPhotos.Failed(IndexFailure.Storing)))

    @Test
    fun threePhotos() = capture("threePhotos", GridUiState(Access.Granted, GridPhotos.Ready(photos(1, 2, 3))))

    @Test
    fun aPhotoWithEdits() = capture("aPhotoWithEdits", GridUiState(Access.Granted, GridPhotos.Ready(stacked)))

    @Test
    @Config(qualifiers = "+night")
    fun aPhotoWithEditsAtNight() = capture("aPhotoWithEditsAtNight", GridUiState(Access.Granted, GridPhotos.Ready(stacked)))

    @Test
    fun videos() = capture("videos", GridUiState(Access.Granted, GridPhotos.Ready(withVideos)))

    @Test
    @Config(qualifiers = "+night")
    fun videosAtNight() = capture("videosAtNight", GridUiState(Access.Granted, GridPhotos.Ready(withVideos)))

    @Test
    @Config(qualifiers = "ar-rXB-w360dp-h640dp-xhdpi")
    fun videosFromRightToLeft() = capture("videosFromRightToLeft", GridUiState(Access.Granted, GridPhotos.Ready(withVideos)))

    @Test
    fun largeThumbnails() = capture("largeThumbnails", GridUiState(Access.Granted, GridPhotos.Ready(photos(1, 2, 3, 4, 5)), size = ThumbnailSize.Large))

    @Test
    @Config(qualifiers = "ru-w320dp-h640dp-xhdpi")
    fun openMenuInRussian() {
        showUnderBars(portraitBars)
        compose.onNodeWithContentDescription("Меню").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNode(isPopup()).captureScreenshot("GridContent_openMenuInRussian")
    }

    @Test
    @Config(qualifiers = "w640dp-h360dp-land-xhdpi")
    fun openMenuInLandscape() = captureOpenMenu("openMenuInLandscape")

    @Test
    @Config(qualifiers = "ar-rXB-w360dp-h640dp-xhdpi")
    fun openMenuFromRightToLeft() {
        showUnderBars(portraitBars)
        compose.onNode(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNode(isPopup()).captureScreenshot("GridContent_openMenuFromRightToLeft")
    }

    @Test
    fun openMenu() = captureOpenMenu("openMenu")

    @Test
    @Config(qualifiers = "+night")
    fun openMenuAtNight() = captureOpenMenu("openMenuAtNight")

    @Test
    fun underTheBarsAtRest() {
        showUnderBars(portraitBars)
        compose.onRoot().captureScreenshot("GridContent_underTheBarsAtRest")
    }

    @Test
    fun underTheBarsScrolled() {
        showUnderBars(portraitBars)
        scrollBetweenRows()
        compose.onRoot().captureScreenshot("GridContent_underTheBarsScrolled")
    }

    @Test
    @Config(qualifiers = "+night")
    fun underTheBarsAtNight() {
        showUnderBars(portraitBars)
        scrollBetweenRows()
        compose.onRoot().captureScreenshot("GridContent_underTheBarsAtNight")
    }

    @Test
    fun underTheBarsAtTheEnd() {
        showUnderBars(portraitBars)
        compose.onNode(hasScrollAction()).performScrollToIndex(39)
        compose.onRoot().captureScreenshot("GridContent_underTheBarsAtTheEnd")
    }

    @Test
    @Config(qualifiers = "w640dp-h360dp-land-xhdpi")
    fun besideACutoutInLandscape() {
        showUnderBars(WindowInsets(left = 40.dp, top = 24.dp, right = 48.dp, bottom = 0.dp))
        compose.onRoot().captureScreenshot("GridContent_besideACutoutInLandscape")
    }

    @Test
    fun partialUnderTheBars() {
        showUnderBars(portraitBars, Access.Partial)
        compose.onRoot().captureScreenshot("GridContent_partialUnderTheBars")
    }

    private val withVideos = listOf(video(1, 5_400), video(2, 3_725_000), video(3, 0)) + photos(4)
    private val stacked = photos(1, 2, 3).zip(listOf(1, 2, 12)) { photo, versions -> photo.copy(versions = versions) }

    private val portraitBars = WindowInsets(left = 0.dp, top = 40.dp, right = 0.dp, bottom = 48.dp)

    private fun captureOpenMenu(name: String) {
        showUnderBars(portraitBars)
        compose.onNodeWithContentDescription("Menu").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNode(isPopup()).captureScreenshot("GridContent_$name")
    }

    private fun scrollBetweenRows() {
        compose.onNode(hasScrollAction()).performSemanticsAction(SemanticsActions.ScrollBy) { scroll -> assertTrue(scroll(0f, 240f)) }
    }

    private fun showUnderBars(bars: WindowInsets, access: Access = Access.Granted) {
        val state = GridUiState(access, GridPhotos.Ready(photos(*LongArray(40) { it + 1L })))
        compose.setContent {
            CompositionLocalProvider(LocalSafeArea provides bars) {
                WithFakePhotos { PureTheme { GridContent(state, onRequestAccess = {}, onOpenSettings = {}, onTryAgain = {}, onOpenViewer = {}) } }
            }
        }
    }

    private fun capture(name: String, state: GridUiState) {
        compose.setContent { WithFakePhotos { PureTheme { GridContent(state, onRequestAccess = {}, onOpenSettings = {}, onTryAgain = {}, onOpenViewer = {}) } } }
        compose.onRoot().captureScreenshot("GridContent_$name")
    }
}
