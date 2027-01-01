package purenav.app.editor

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import purenav.app.testing.WithFakePhotos
import purenav.app.testing.captureScreenshot
import purenav.app.ui.PureTheme
import purenav.core.data.EditDraft
import purenav.core.model.CropFrame
import purenav.core.model.EditOperation
import purenav.core.model.MediaId
import purenav.core.model.QuarterTurn

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp-xhdpi")
class EditorContentScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun saving() = capture("saving", cropping(middle).copy(save = Save.Running))

    @Test
    fun saveFailed() = capture("saveFailed", cropping(middle).copy(save = Save.Failed))

    @Test
    fun wholePhoto() = capture("wholePhoto", cropping(CropFrame.WholePhoto))

    @Test
    fun cropped() = capture("cropped", cropping(middle))

    @Test
    @Config(qualifiers = "+night")
    fun croppedAtNight() = capture("croppedAtNight", cropping(middle))

    @Test
    fun tallPhoto() = capture("tallPhoto", cropping(middle, width = 1000, height = 3000))

    @Test
    @Config(qualifiers = "w640dp-h360dp-land-xhdpi")
    fun landscape() = capture("landscape", cropping(middle))

    @Test
    fun rotated() = capture("rotated", editing(EditOperation.Rotate(QuarterTurn.Right)))

    @Test
    @Config(qualifiers = "+night")
    fun upsideDownAtNight() = capture("upsideDownAtNight", editing(EditOperation.Rotate(QuarterTurn.UpsideDown)))

    @Test
    fun unopenable() = capture("unopenable", EditorUiState.Unopenable)

    private val middle = CropFrame(0.2f, 0.15f, 0.75f, 0.8f)

    private fun cropping(frame: CropFrame, width: Int = 4000, height: Int = 3000) = editing(EditOperation.Crop(frame), width, height)

    private fun editing(operation: EditOperation, width: Int = 4000, height: Int = 3000) =
        EditorUiState.Editing(EditDraft(MediaId(2), "content://media/external/images/media/2", width, height, operation))

    private fun capture(name: String, state: EditorUiState) {
        compose.setContent { WithFakePhotos { PureTheme { EditorContent(state, onFrameMoved = {}, onRotate = {}, onPictureFailed = {}, onCancel = {}, onSave = {}) } } }
        compose.onRoot().captureScreenshot("EditorContent_$name")
    }
}
