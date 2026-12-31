package purenav.app.gallery

import android.database.SQLException
import androidx.sqlite.driver.AndroidSQLiteDriver
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import purenav.app.testing.inMemoryDatabase
import purenav.core.data.Access
import purenav.core.data.AccessDialog
import purenav.core.data.DatabaseErrors
import purenav.core.data.Gallery
import purenav.core.data.GalleryRead
import purenav.core.data.IndexFailure
import purenav.core.data.MediaIndexer
import purenav.core.data.MediaRepository
import purenav.core.data.MediaSource
import purenav.core.db.MediaRow
import purenav.core.model.MediaId
import purenav.core.model.MediaWire
import purenav.core.model.ThumbnailSize
import purenav.core.testing.FailingDriver
import purenav.core.testing.FakeMediaSource
import purenav.core.testing.FakePermissionStatus
import purenav.core.testing.FakeSettingsStore

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class GridViewModelTest {
    private val main = StandardTestDispatcher()
    private val source = FakeMediaSource(listOf(wire(1, takenAt = 10), wire(2, takenAt = 20)))
    private val driver = FailingDriver(AndroidSQLiteDriver())
    private val dao by lazy { inMemoryDatabase(main, driver).mediaDao() }
    private val errors = DatabaseErrors { it is SQLException }
    private val permissions = FakePermissionStatus(Access.NeedsPermission)
    private var settings = FakeSettingsStore()

    @BeforeTest
    fun setMain() {
        Dispatchers.setMain(main)
    }

    @AfterTest
    fun resetMain() {
        Dispatchers.resetMain()
    }

    @Test
    fun aQuickFirstReadNeverSaysLoading() = runTest(main) {
        permissions.set(Access.Granted)
        val gallery = FakeMediaSource(initial = null)
        val seen = collect(viewModel(gallery = gallery))
        advanceTimeBy(299)
        gallery.publish(listOf(wire(1, takenAt = 10)))
        advanceTimeBy(5_000)
        assertEquals(GridPhotos.Starting, seen.first().photos)
        assertEquals(listOf(listOf(MediaId(1))), seen.drop(1).map { it.ids() })
    }

    @Test
    fun noPhotoIsShownBeforeTheSizeIsKnown() = runTest(main) {
        permissions.set(Access.Granted)
        settings = FakeSettingsStore(initial = null)
        val seen = collect(viewModel())
        advanceTimeBy(5_000)
        assertEquals(listOf<GridPhotos>(GridPhotos.Starting), seen.map { it.photos })
        settings.change { it.copy(size = ThumbnailSize.Large) }
        runCurrent()
        assertEquals(ThumbnailSize.Large, seen.last().size)
        assertEquals(listOf(MediaId(2), MediaId(1)), seen.last().ids())
        assertEquals(2, seen.size)
    }

    @Test
    fun choosingASizeChangesTheGridAtOnce() = runTest(main) {
        permissions.set(Access.Granted)
        val vm = viewModel()
        val seen = collect(vm)
        runCurrent()
        vm.onChooseSize(ThumbnailSize.Medium)
        runCurrent()
        assertEquals(ThumbnailSize.Medium, seen.last().size)
        assertEquals(listOf(MediaId(2), MediaId(1)), seen.last().ids())
    }

    @Test
    fun aSlowFirstReadSaysLoadingThenShowsThePhotos() = runTest(main) {
        permissions.set(Access.Granted)
        val gallery = FakeMediaSource(initial = null)
        val seen = collect(viewModel(gallery = gallery))
        advanceTimeBy(301)
        assertEquals(GridPhotos.Loading, seen.last().photos)
        gallery.publish(listOf(wire(1, takenAt = 10)))
        runCurrent()
        assertEquals(listOf(MediaId(1)), seen.last().ids())
        assertEquals(3, seen.size)
    }

    @Test
    fun noPhotosIsSaidOnlyAfterAReadFoundNone() = runTest(main) {
        permissions.set(Access.Granted)
        val gallery = FakeMediaSource(initial = null)
        val seen = collect(viewModel(gallery = gallery))
        advanceTimeBy(301)
        gallery.publish(emptyList())
        runCurrent()
        assertEquals(listOf(GridPhotos.Starting, GridPhotos.Loading, GridPhotos.Ready(emptyList())), seen.map { it.photos })
    }

    @Test
    fun storedPhotosShowAtOnceWhileTheGalleryIsReadOrFails() = runTest(main) {
        permissions.set(Access.Granted)
        val gallery = FakeMediaSource(initial = null)
        val seen = collect(viewModel(listOf(row(9)), gallery))
        advanceTimeBy(5_000)
        gallery.fail()
        advanceTimeBy(5_000)
        assertEquals(GridPhotos.Starting, seen.first().photos)
        assertEquals(listOf(listOf(MediaId(9))), seen.drop(1).map { it.ids() })
    }

    @Test
    fun aFailedFirstReadOffersToTryAgain() = runTest(main) {
        permissions.set(Access.Granted)
        val gallery = FakeMediaSource(initial = null)
        val vm = viewModel(gallery = gallery)
        val seen = collect(vm)
        runCurrent()
        gallery.fail()
        runCurrent()
        assertEquals(GridPhotos.Failed(IndexFailure.Reading), seen.last().photos)
        vm.onTryAgain()
        gallery.publish(listOf(wire(1, takenAt = 10)))
        runCurrent()
        assertEquals(listOf(MediaId(1)), seen.last().ids())
    }

    @Test
    fun aFirstReadThatCannotBeStoredOffersToTryAgain() = runTest(main) {
        permissions.set(Access.Granted)
        val gallery = FakeMediaSource(listOf(wire(1, takenAt = 10)))
        driver.fail(SQLException(), "INTO `media`")
        val vm = viewModel(gallery = gallery)
        val seen = collect(vm)
        runCurrent()
        assertEquals(GridPhotos.Failed(IndexFailure.Storing), seen.last().photos)
        driver.work()
        vm.onTryAgain()
        runCurrent()
        assertEquals(listOf(MediaId(1)), seen.last().ids())
    }

    @Test
    fun aSlowRetrySaysLoading() = runTest(main) {
        permissions.set(Access.Granted)
        val gallery = SilentRefreshSource()
        val vm = viewModel(gallery = gallery)
        val seen = collect(vm)
        runCurrent()
        assertEquals(GridPhotos.Failed(IndexFailure.Reading), seen.last().photos)
        vm.onTryAgain()
        advanceTimeBy(299)
        assertEquals(GridPhotos.Failed(IndexFailure.Reading), seen.last().photos)
        advanceTimeBy(2)
        assertEquals(GridPhotos.Loading, seen.last().photos)
    }

    @Test
    fun moreAccessAfterAnEmptyReadIsNotNoPhotosYet() = runTest(main) {
        permissions.set(Access.Partial)
        val gallery = FakeMediaSource(emptyList())
        val seen = collect(viewModel(gallery = gallery))
        runCurrent()
        assertEquals(GridUiState(Access.Partial, GridPhotos.Ready(emptyList())), seen.last())
        permissions.set(Access.Granted)
        advanceTimeBy(301)
        assertEquals(GridUiState(Access.Granted, GridPhotos.Loading), seen.last())
        gallery.publish(listOf(wire(1, takenAt = 10)))
        runCurrent()
        assertEquals(listOf(MediaId(1)), seen.last().ids())
    }

    @Test
    fun withoutAccessThereAreNoItemsEvenIfTheDatabaseHasSome() = runTest(main) {
        val seen = collect(viewModel(listOf(row(9))))
        runCurrent()
        assertEquals(GridUiState(Access.NeedsPermission, GridPhotos.Ready(emptyList())), seen.last())
    }

    @Test
    fun grantedAccessShowsThePhotosNewestFirst() = runTest(main) {
        permissions.set(Access.Granted)
        val seen = collect(viewModel())
        runCurrent()
        assertEquals(Access.Granted, seen.last().access)
        assertEquals(listOf(MediaId(2), MediaId(1)), seen.last().ids())
    }

    @Test
    fun partialAccessShowsWhatWasShared() = runTest(main) {
        permissions.set(Access.Partial)
        val seen = collect(viewModel())
        runCurrent()
        assertEquals(Access.Partial, seen.last().access)
        assertEquals(2, seen.last().ids().size)
    }

    @Test
    fun grantingAccessLaterFillsTheGrid() = runTest(main) {
        val seen = collect(viewModel())
        runCurrent()
        permissions.set(Access.Granted)
        runCurrent()
        assertEquals(2, seen.last().ids().size)
    }

    @Test
    fun onResumeRereadsAccessAndTheGallery() = runTest(main) {
        permissions.set(Access.Granted)
        val vm = viewModel()
        collect(vm)
        runCurrent()
        vm.onResume()
        runCurrent()
        assertEquals(1, permissions.refreshCount)
        assertEquals(2, source.readCount)
    }

    @Test
    fun anAnswerToTheDialogRereadsAccessAndTheGallery() = runTest(main) {
        permissions.set(Access.Granted)
        val vm = viewModel()
        collect(vm)
        runCurrent()
        vm.onAccessAnswer(rationaleBefore = false, rationaleAfter = false)
        runCurrent()
        assertEquals(1, permissions.refreshCount)
        assertEquals(2, source.readCount)
    }

    @Test
    fun aBlockedDialogIsSaidUntilAccessComesFromSettings() = runTest(main) {
        val vm = viewModel()
        val seen = collect(vm)
        runCurrent()
        vm.onAccessAnswer(rationaleBefore = true, rationaleAfter = false)
        runCurrent()
        assertEquals(AccessDialog.Blocked, seen.last().dialog)
        permissions.set(Access.Granted)
        vm.onResume()
        runCurrent()
        assertEquals(AccessDialog.Expected, seen.last().dialog)
        assertEquals(2, seen.last().ids().size)
    }

    private suspend fun TestScope.viewModel(stored: List<MediaRow> = emptyList(), gallery: MediaSource = source): GridViewModel {
        dao.replaceSnapshot(stored)
        val indexer = MediaIndexer(gallery, dao, permissions, main, backgroundScope, errors)
        return GridViewModel(MediaRepository(dao, indexer, main, errors), Gallery(permissions, indexer), settings)
    }

    private fun TestScope.collect(vm: GridViewModel): List<GridUiState> {
        val seen = mutableListOf<GridUiState>()
        backgroundScope.launch { vm.state.collect { seen += it } }
        return seen
    }

    private fun GridUiState.ids() = (photos as GridPhotos.Ready).items.map { it.id }

    private fun row(id: Long) = MediaRow(id, "content://media/external/images/media/$id", 100, 100, 0, 0, "image/jpeg", null)

    private fun wire(id: Long, takenAt: Long) =
        MediaWire(id, "content://media/external/images/media/$id", 100, 100, 0, takenAt, "image/jpeg", null)

    private class SilentRefreshSource : MediaSource {
        private var isFirst = true

        override val changes = emptyFlow<Unit>()

        override suspend fun read(): GalleryRead = if (isFirst) GalleryRead.Failed.also { isFirst = false } else awaitCancellation()
    }
}
