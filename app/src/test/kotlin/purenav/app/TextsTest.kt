package purenav.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.media3.common.MediaItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import purenav.app.about.AboutContent
import purenav.app.about.libraries
import purenav.app.editor.EditorContent
import purenav.app.editor.EditorUiState
import purenav.app.editor.Save
import purenav.app.gallery.GridContent
import purenav.app.gallery.GridPhotos
import purenav.app.gallery.GridUiState
import purenav.app.gallery.photos
import purenav.app.gallery.video
import purenav.app.testing.FakePlayer
import purenav.app.testing.WithFakePhotos
import purenav.app.ui.PureTheme
import purenav.app.viewer.VideoPlayer
import purenav.app.viewer.EditActions
import purenav.app.viewer.EditBar
import purenav.app.viewer.PhotoSteps
import purenav.app.viewer.ViewerContent
import purenav.app.viewer.ViewerUiState
import purenav.core.data.Access
import purenav.core.data.AccessDialog
import purenav.core.data.EditDraft
import purenav.core.data.IndexFailure
import purenav.core.model.CropFrame
import purenav.core.model.EditOperation
import purenav.core.model.MediaId
import purenav.core.model.QuarterTurn

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "$PSEUDO_ENGLISH-w411dp-h2000dp")
class TextsTest {
    @get:Rule
    val compose = createComposeRule()

    private val photos = photos(1, 2).map { it.copy(versions = it.id.value.toInt()) }

    @Test
    fun theGridSpeaksTheUsersLanguage() = inEveryState(
        GridUiState(Access.NeedsPermission, GridPhotos.Ready(emptyList()), AccessDialog.Doubtful),
        GridUiState(Access.Granted, GridPhotos.Loading),
        GridUiState(Access.Granted, GridPhotos.Failed(IndexFailure.Reading)),
        GridUiState(Access.Granted, GridPhotos.Failed(IndexFailure.Storing)),
        GridUiState(Access.Partial, GridPhotos.Ready(emptyList())),
        GridUiState(Access.Granted, GridPhotos.Ready(photos + video(3, 65_000) + video(4, 0))),
    ) { state -> GridContent(state, onRequestAccess = {}, onOpenSettings = {}, onTryAgain = {}, onOpenViewer = {}) }

    @Test
    fun theMenuSpeaksTheUsersLanguage() {
        show { GridContent(GridUiState(Access.Granted, GridPhotos.Ready(photos)), onRequestAccess = {}, onOpenSettings = {}, onTryAgain = {}, onOpenViewer = {}) }
        compose.onNode(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)).performClick()
        compose.onNode(isPopup()).assertExists()
        assertNoneIsFixed(except = setOf("en", "ru", "English", "Русский"))
    }

    @Test
    fun aPhotoSpeaksTheUsersLanguage() = inEveryState(
        ViewerUiState.Ready(photos.first()),
        ViewerUiState.Loading,
        ViewerUiState.Ready(video(3, 65_000)),
        ViewerUiState.Unopenable,
        ViewerUiState.NotFound,
        ViewerUiState.NotAmongPicked,
        ViewerUiState.Failed(IndexFailure.Reading),
        ViewerUiState.Failed(IndexFailure.Storing),
        ViewerUiState.NeedsAccess(AccessDialog.Doubtful),
    ) { state ->
        ViewerContent(state, onRequestAccess = {}, onOpenSettings = {}, onTryAgain = {}, onPictureFailed = {}, steps = PhotoSteps(photos(1, 2, 3).map { it.id }, index = 1, onShowPhoto = {}))
    }

    @Test
    fun aVideoSpeaksTheUsersLanguage() {
        val player = FakePlayer().apply { setMediaItem(MediaItem.fromUri("content://media/external/video/media/3")); prepare() }
        show { VideoPlayer(player, onSwitchSound = {}) {} }
        assertNoneIsFixed(except = setOf("00:00", "01:05", "0.0"))
    }

    @Test
    fun theEditBarSpeaksTheUsersLanguage() {
        show { EditBar(photos.last(), EditActions(edit = {}, undo = {}, redo = {})) }
        assertNoneIsFixed()
    }

    @Test
    fun theEditorSpeaksTheUsersLanguage() = inEveryState(
        EditorUiState.Loading,
        EditorUiState.Unopenable,
        EditorUiState.NotFound,
        editing(EditOperation.Crop(CropFrame.WholePhoto)),
        editing(EditOperation.Crop(CropFrame.WholePhoto)).copy(save = Save.Running),
        editing(EditOperation.Rotate(QuarterTurn.Right)).copy(save = Save.Failed),
    ) { state -> EditorContent(state, onFrameMoved = {}, onRotate = {}, onPictureFailed = {}, onCancel = {}, onSave = {}) }

    @Test
    fun aboutSpeaksTheUsersLanguageExceptForNames() {
        show { AboutContent("1.0", libraries, onBack = {}, onOpenLicense = {}) }
        assertNoneIsFixed(except = libraries.map { it.name }.toSet() + "Pure Navigation" + "Apache License 2.0" + "MIT License")
    }

    private fun editing(operation: EditOperation) =
        EditorUiState.Editing(EditDraft(MediaId(2), "content://media/external/images/media/2", 400, 300, operation))

    private fun <T> inEveryState(vararg states: T, screen: @Composable (T) -> Unit) {
        var state by mutableStateOf(states.first())
        show { screen(state) }
        states.forEach {
            state = it
            compose.waitForIdle()
            assertNoneIsFixed()
        }
    }

    private fun show(screen: @Composable () -> Unit) = compose.setContent { WithFakePhotos { PureTheme { screen() } } }

    private fun assertNoneIsFixed(except: Set<String> = emptySet()) {
        val texts = compose.onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes().flatMap(::textsOf)
        assertTrue(texts.isNotEmpty())
        assertEquals(emptyList(), texts.filter { !it.startsWith("[") && it !in except })
    }

    private fun textsOf(node: SemanticsNode): List<String> = with(node.config) {
        getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
            getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
            listOfNotNull(getOrNull(SemanticsProperties.StateDescription)) +
            getOrNull(SemanticsActions.CustomActions).orEmpty().map { it.label }
    }
}

private const val PSEUDO_ENGLISH = "en-rXA"
