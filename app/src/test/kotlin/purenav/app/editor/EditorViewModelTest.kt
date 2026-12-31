package purenav.app.editor

import android.database.SQLException
import androidx.sqlite.driver.AndroidSQLiteDriver
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import purenav.app.testing.inMemoryDatabase
import purenav.core.data.Access
import purenav.core.data.ContinuationStore
import purenav.core.data.CopyPlace
import purenav.core.data.DatabaseErrors
import purenav.core.data.EditDraft
import purenav.core.data.EditHistory
import purenav.core.data.EditSaver
import purenav.core.data.MediaIndexer
import purenav.core.data.MediaRepository
import purenav.core.model.CropFrame
import purenav.core.model.EditOperation
import purenav.core.model.MediaId
import purenav.core.model.MediaWire
import purenav.core.model.QuarterTurn
import purenav.core.nav.Route
import purenav.core.testing.FailingDriver
import purenav.core.testing.FakeMediaSource
import purenav.core.testing.FakePermissionStatus
import purenav.core.testing.FakePhotoCopies

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class EditorViewModelTest {
    private val main = StandardTestDispatcher()
    private val gallery = FakeMediaSource(listOf(MediaWire(7, URI, 400, 300, 0, 0, "image/jpeg", null, "IMG_7.jpg", "DCIM/")))
    private val driver = FailingDriver(AndroidSQLiteDriver())
    private val database by lazy { inMemoryDatabase(main, driver) }
    private val errors = DatabaseErrors { it is SQLException }
    private val copies = FakePhotoCopies()
    private val continuations by lazy { ContinuationStore(database.editDraftDao(), copies, errors) }
    private val moved = CropFrame(0.1f, 0.2f, 0.9f, 0.8f)

    @BeforeTest
    fun setMain() {
        Dispatchers.setMain(main)
    }

    @AfterTest
    fun resetMain() {
        Dispatchers.resetMain()
    }

    @Test
    fun aTurnIsStoredAndSavedAsOneOperation() = runTest(main) {
        val vm = viewModel()
        runCurrent()
        vm.onRotate()
        runCurrent()
        val turned = EditOperation.Rotate(QuarterTurn.Right)
        assertEquals(turned, continuations.find(MediaId(7))?.operation)
        vm.onSave()
        runCurrent()
        assertEquals(turned, copies.all.values.single().operation)
    }

    @Test
    fun aStartedCropIsNotLostToATurn() = runTest(main) {
        val vm = viewModel()
        runCurrent()
        vm.onFrameMoved(moved)
        assertEquals(false, (vm.state.value as EditorUiState.Editing).canRotate)
        vm.onRotate()
        assertEquals(EditOperation.Crop(moved), (vm.state.value as EditorUiState.Editing).draft.operation)
    }

    @Test
    fun theWholePhotoIsNothingToSave() = runTest(main) {
        val vm = viewModel()
        runCurrent()
        vm.onSave()
        runCurrent()
        assertEquals(Save.NotStarted, (vm.state.value as EditorUiState.Editing).save)
        assertEquals(0, copies.all.size)
    }

    @Test
    fun aFailedSaveKeepsTheFrameAndCanBeTriedAgain() = runTest(main) {
        copies.canWrite = false
        val vm = viewModel()
        runCurrent()
        vm.onFrameMoved(moved)
        vm.onSave()
        assertEquals(Save.Running, (vm.state.value as EditorUiState.Editing).save)
        runCurrent()
        assertEquals(EditorUiState.Editing(draft(moved), Save.Failed), vm.state.value)
        assertEquals(0, copies.all.size)
        assertEquals(true, (vm.state.value as EditorUiState.Editing).canSave)
    }

    @Test
    fun aCropThatWasSavedBeforeTheProcessEndedIsDone() = runTest(main) {
        val copy = checkNotNull(copies.create(CopyPlace(null, "DCIM/", "IMG_7_edit1.jpg")))
        copies.publish(copy)
        continuations.begin(draft(moved).copy(copy = copy))
        val vm = viewModel()
        runCurrent()
        assertEquals(Save.Done, (vm.state.value as EditorUiState.Editing).save)
    }

    @Test
    fun aNewEditStartsWithTheWholePhotoAndADraft() = runTest(main) {
        val vm = viewModel()
        assertEquals(EditorUiState.Loading, vm.state.value)
        runCurrent()
        assertEquals(EditorUiState.Editing(draft(CropFrame.WholePhoto)), vm.state.value)
        assertEquals(draft(CropFrame.WholePhoto), continuations.find(MediaId(7)))
    }

    @Test
    fun aPhotoOnceListedIsThereAtOnce() = runTest(main) {
        val repository = repository()
        repository.all.first { it.photos.isNotEmpty() }
        assertEquals(EditOperation.Nothing, (viewModel(repository = repository).state.value as EditorUiState.Editing).draft.operation)
    }

    @Test
    fun aMovedFrameIsShownAtOnceAndStored() = runTest(main) {
        val vm = viewModel()
        runCurrent()
        vm.onFrameMoved(moved)
        assertEquals(EditOperation.Crop(moved), (vm.state.value as EditorUiState.Editing).draft.operation)
        runCurrent()
        assertEquals(EditOperation.Crop(moved), continuations.find(MediaId(7))?.operation)
    }

    @Test
    fun aStoredDraftComesBackWithoutTheGallery() = runTest(main) {
        continuations.begin(draft(moved))
        gallery.fail()
        val vm = viewModel()
        runCurrent()
        assertEquals(EditorUiState.Editing(draft(moved)), vm.state.value)
    }

    @Test
    fun aFullDatabaseDoesNotStopTheEdit() = runTest(main) {
        driver.fail(SQLException(), "FROM edit_draft", "INTO `edit_draft`", "UPDATE edit_draft")
        val vm = viewModel()
        runCurrent()
        vm.onFrameMoved(moved)
        runCurrent()
        assertEquals(EditOperation.Crop(moved), (vm.state.value as EditorUiState.Editing).draft.operation)
    }

    @Test
    fun aPhotoThatIsGoneSaysSo() = runTest(main) {
        val vm = viewModel(photo = 8)
        runCurrent()
        assertEquals(EditorUiState.NotFound, vm.state.value)
    }

    @Test
    fun aPictureThatCannotBeOpenedSaysSo() = runTest(main) {
        val vm = viewModel()
        runCurrent()
        vm.onPictureFailed()
        assertEquals(EditorUiState.Unopenable, vm.state.value)
    }

    private fun draft(frame: CropFrame) = EditDraft(MediaId(7), URI, 400, 300, EditOperation.Crop(frame))

    private fun TestScope.viewModel(photo: Long = 7, repository: MediaRepository = repository()) =
        EditorViewModel(Route.Editor(MediaId(photo)), continuations, repository, EditSaver(continuations, copies, repository, EditHistory(database.shownVersionDao(), repository, errors)))

    private fun TestScope.repository(): MediaRepository {
        val indexer = MediaIndexer(gallery, database.mediaDao(), FakePermissionStatus(Access.Granted), main, backgroundScope, errors)
        return MediaRepository(database.mediaDao(), indexer, main, errors)
    }

    private companion object {
        const val URI = "content://media/external/images/media/7"
    }
}
