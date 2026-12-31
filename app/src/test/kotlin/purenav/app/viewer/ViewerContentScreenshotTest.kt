package purenav.app.viewer

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import kotlin.test.Test
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import purenav.app.testing.WithFakePhotos
import purenav.app.testing.captureScreenshot
import purenav.app.ui.PureTheme
import purenav.core.data.AccessDialog
import purenav.core.data.IndexFailure
import purenav.core.model.MediaData
import purenav.core.model.MediaId

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp-xhdpi")
class ViewerContentScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun loading() = capture("loading", ViewerUiState.Loading)

    @Test
    fun ready() = capture("ready", ViewerUiState.Ready(MediaData(MediaId(2), "content://media/external/images/media/2", 4032, 3024, 0)))

    @Test
    @Config(qualifiers = "+night")
    fun readyAtNight() = capture("readyAtNight", ViewerUiState.Ready(MediaData(MediaId(2), "content://media/external/images/media/2", 4032, 3024, 0)))

    @Test
    fun needsAccess() = capture("needsAccess", ViewerUiState.NeedsAccess(AccessDialog.Expected))

    @Test
    fun needsAccessInSettings() = capture("needsAccessInSettings", ViewerUiState.NeedsAccess(AccessDialog.Blocked))

    @Test
    fun unopenable() = capture("unopenable", ViewerUiState.Unopenable)

    @Test
    fun notFound() = capture("notFound", ViewerUiState.NotFound)

    @Test
    fun notAmongPicked() = capture("notAmongPicked", ViewerUiState.NotAmongPicked)

    @Test
    fun unreadable() = capture("unreadable", ViewerUiState.Failed(IndexFailure.Reading))

    @Test
    fun unstorable() = capture("unstorable", ViewerUiState.Failed(IndexFailure.Storing))

    private fun capture(name: String, state: ViewerUiState) {
        compose.setContent { WithFakePhotos { PureTheme { ViewerContent(state, onRequestAccess = {}, onOpenSettings = {}, onTryAgain = {}, onPictureFailed = {}) } } }
        compose.onRoot().captureScreenshot("ViewerContent_$name")
    }
}
