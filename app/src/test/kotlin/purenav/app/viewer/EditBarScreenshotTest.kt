package purenav.app.viewer

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import purenav.app.gallery.photos
import purenav.app.testing.captureScreenshot
import purenav.app.ui.PureTheme
import purenav.app.ui.Spacing

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp-xhdpi")
class EditBarScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun noEdits() = capture("noEdits", versions = 1, version = 0)

    @Test
    fun newest() = capture("newest", versions = 3, version = 2)

    @Test
    fun undone() = capture("undone", versions = 3, version = 1)

    @Test
    @Config(qualifiers = "+night")
    fun originalAtNight() = capture("originalAtNight", versions = 3, version = 0)

    @Test
    @Config(qualifiers = "+iw")
    fun undoneFromRightToLeft() = capture("undoneFromRightToLeft", versions = 3, version = 1)

    private fun capture(name: String, versions: Int, version: Int) {
        compose.setContent {
            PureTheme {
                Box(Modifier.padding(Spacing.screenMargin)) {
                    EditBar(photos(1).single().copy(versions = versions, version = version), EditActions(edit = {}, undo = {}, redo = {}))
                }
            }
        }
        compose.onRoot().captureScreenshot("EditBar_$name")
    }
}
