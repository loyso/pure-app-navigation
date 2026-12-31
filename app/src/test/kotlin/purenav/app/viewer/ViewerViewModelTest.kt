package purenav.app.viewer

import android.database.SQLException
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import purenav.core.data.Access
import purenav.core.data.AccessDialog
import purenav.core.data.MediaIndexer
import purenav.core.data.MediaRepository
import purenav.core.db.MediaRow
import purenav.core.model.MediaId
import purenav.core.model.MediaWire
import purenav.core.nav.Route
import purenav.core.testing.FakeMediaDao
import purenav.core.testing.FakeMediaSource
import purenav.core.testing.FakePermissionStatus
import purenav.core.testing.FakeShownVersionDao

@OptIn(ExperimentalCoroutinesApi::class)
class ViewerViewModelTest {
    private val main = StandardTestDispatcher()
    private val permissions = FakePermissionStatus(Access.NeedsPermission)
    private val source = FakeMediaSource()

    @BeforeTest
    fun setMain() {
        Dispatchers.setMain(main)
    }

    @AfterTest
    fun resetMain() {
        Dispatchers.resetMain()
    }

    @Test
    fun startsLoading() = runTest(main) {
        val vm = viewModel(FakeMediaDao(listOf(row(42))))
        assertEquals(ViewerUiState.Loading, vm.state.value)
    }

    @Test
    fun aPhotoTheGridHasListedIsThereFromTheFirstMoment() = runTest(main) {
        val vm = viewModel(FakeMediaDao(listOf(row(42))), gallery = listOf(wire(42)), access = Access.Granted, listed = true)
        assertEquals(MediaId(42), (vm.state.value as ViewerUiState.Ready).media.id)
    }

    @Test
    fun aListedPhotoIsNotShownWithoutAccess() = runTest(main) {
        val vm = viewModel(FakeMediaDao(listOf(row(42))), listed = true)
        assertEquals(ViewerUiState.Loading, vm.state.value)
    }

    @Test
    fun aStoredPhotoIsReady() = runTest(main) {
        val vm = viewModel(FakeMediaDao(listOf(row(42))), gallery = listOf(wire(42)), access = Access.Granted)
        val seen = collect(vm)
        runCurrent()
        assertEquals(listOf(ViewerUiState.Loading::class, ViewerUiState.Ready::class), seen.map { it::class })
        assertEquals(MediaId(42), (seen.last() as ViewerUiState.Ready).media.id)
    }

    @Test
    fun aMissingPhotoIsNotFound() = runTest(main) {
        val vm = viewModel(FakeMediaDao(), access = Access.Granted)
        val seen = collect(vm)
        runCurrent()
        assertEquals(ViewerUiState.NotFound, seen.last())
    }

    @Test
    fun aFreshInstallShowsThePhotoAndNeverNotFound() = runTest(main) {
        val vm = viewModel(FakeMediaDao(), gallery = listOf(wire(42)), access = Access.Granted)
        val seen = collect(vm)
        runCurrent()
        assertEquals(listOf(ViewerUiState.Loading::class, ViewerUiState.Ready::class), seen.map { it::class })
    }

    @Test
    fun withoutGalleryAccessAMissingPhotoAsksForAccess() = runTest(main) {
        val vm = viewModel(FakeMediaDao(), gallery = listOf(wire(42)))
        val seen = collect(vm)
        runCurrent()
        assertEquals(NEEDS_ACCESS, seen.last())
    }

    @Test
    fun withoutGalleryAccessAStoredPhotoAsksForItUntilItIsBack() = runTest(main) {
        val vm = viewModel(FakeMediaDao(listOf(row(42))), gallery = listOf(wire(42)))
        val seen = collect(vm)
        runCurrent()
        assertEquals(NEEDS_ACCESS, seen.last())
        permissions.set(Access.Granted)
        vm.onAccessAnswer(rationaleBefore = false, rationaleAfter = false)
        runCurrent()
        assertEquals(listOf(ViewerUiState.Loading::class, ViewerUiState.NeedsAccess::class, ViewerUiState.Ready::class), seen.map { it::class })
    }

    @Test
    fun losingAccessWhileThePhotoIsOpenAsksForIt() = runTest(main) {
        val vm = viewModel(FakeMediaDao(listOf(row(42))), gallery = listOf(wire(42)), access = Access.Granted)
        val seen = collect(vm)
        runCurrent()
        assertIs<ViewerUiState.Ready>(seen.last())
        permissions.set(Access.NeedsPermission)
        runCurrent()
        assertEquals(NEEDS_ACCESS, seen.last())
    }

    @Test
    fun grantingAccessFromTheViewerIndexesAndShowsThePhoto() = runTest(main) {
        val vm = viewModel(FakeMediaDao(), gallery = listOf(wire(42)))
        val seen = collect(vm)
        runCurrent()
        permissions.set(Access.Granted)
        vm.onAccessAnswer(rationaleBefore = false, rationaleAfter = false)
        runCurrent()
        assertEquals(listOf(ViewerUiState.Loading, NEEDS_ACCESS), seen.take(2))
        assertIs<ViewerUiState.Ready>(seen.last())
        assertTrue(ViewerUiState.NotFound !in seen)
    }

    @Test
    fun withPartialAccessAPhotoThatIsNotPickedMayBeDeletedOrNotAllowed() = runTest(main) {
        val vm = viewModel(FakeMediaDao(listOf(row(42))), gallery = listOf(wire(7)), access = Access.Partial)
        val seen = collect(vm)
        runCurrent()
        assertEquals(ViewerUiState.NotAmongPicked, seen.last())
        assertTrue(ViewerUiState.NotFound !in seen)
    }

    @Test
    fun pickingThePhotoShowsIt() = runTest(main) {
        val vm = viewModel(FakeMediaDao(), gallery = listOf(wire(7)), access = Access.Partial)
        val seen = collect(vm)
        runCurrent()
        source.publish(listOf(wire(7), wire(42)))
        vm.onAccessAnswer(rationaleBefore = false, rationaleAfter = false)
        runCurrent()
        assertIs<ViewerUiState.Ready>(seen.last())
        assertTrue(ViewerUiState.NotFound !in seen)
    }

    @Test
    fun allowingAllPhotosNeverCallsAPhotoGoneBeforeTheGalleryIsReadAgain() = runTest(main) {
        val vm = viewModel(FakeMediaDao(), gallery = listOf(wire(7)), access = Access.Partial)
        val seen = collect(vm)
        runCurrent()
        permissions.set(Access.Granted)
        runCurrent()
        assertEquals(ViewerUiState.NotAmongPicked, seen.last())
        source.publish(listOf(wire(7)))
        runCurrent()
        assertEquals(ViewerUiState.NotFound, seen.last())
    }

    @Test
    fun comingBackReadsTheGalleryAgainOnlyForAPhotoThatIsNotPicked() = runTest(main) {
        val vm = viewModel(FakeMediaDao(), gallery = listOf(wire(7)), access = Access.Partial)
        vm.onResume()
        assertEquals(0, source.refreshCount)
        collect(vm)
        runCurrent()
        vm.onResume()
        assertEquals(1, source.refreshCount)
    }

    @Test
    fun aFailedFirstReadSaysSoAndTryingAgainShowsThePhoto() = runTest(main) {
        val vm = viewModel(FakeMediaDao(), access = Access.Granted)
        source.fail()
        val seen = collect(vm)
        runCurrent()
        assertEquals(ViewerUiState.Unreadable, seen.last())
        assertTrue(ViewerUiState.NotFound !in seen)
        source.publish(listOf(wire(42)))
        vm.onTryAgain()
        runCurrent()
        assertEquals(1, source.refreshCount)
        assertIs<ViewerUiState.Ready>(seen.last())
    }

    @Test
    fun aPhotoThatCannotBeStoredSaysSoAndComingBackTriesAgain() = runTest(main) {
        val dao = FakeMediaDao().apply { storeFailure = SQLException() }
        val vm = viewModel(dao, gallery = listOf(wire(42)), access = Access.Granted)
        val seen = collect(vm)
        runCurrent()
        assertEquals(ViewerUiState.Unstorable, seen.last())
        dao.storeFailure = null
        vm.onResume()
        runCurrent()
        assertIs<ViewerUiState.Ready>(seen.last())
    }

    @Test
    fun aStoredPhotoStaysWhenAReadFails() = runTest(main) {
        val vm = viewModel(FakeMediaDao(listOf(row(42))), access = Access.Granted)
        source.fail()
        val seen = collect(vm)
        runCurrent()
        assertEquals(listOf(ViewerUiState.Loading::class, ViewerUiState.Ready::class), seen.map { it::class })
    }

    @Test
    fun aMissingPhotoIsNotCalledGoneWhileTheLastReadFailed() = runTest(main) {
        val vm = viewModel(FakeMediaDao(), access = Access.Granted)
        val seen = collect(vm)
        runCurrent()
        assertEquals(ViewerUiState.NotFound, seen.last())
        source.fail()
        runCurrent()
        assertEquals(ViewerUiState.Unreadable, seen.last())
        source.publish(emptyList())
        runCurrent()
        assertEquals(ViewerUiState.NotFound, seen.last())
    }

    @Test
    fun comingBackReadsTheGalleryAgainAfterAFailedRead() = runTest(main) {
        val vm = viewModel(FakeMediaDao(), access = Access.Granted)
        source.fail()
        collect(vm)
        runCurrent()
        vm.onResume()
        assertEquals(1, source.refreshCount)
    }

    @Test
    fun aBlockedDialogIsSaidUntilAccessComesFromSettings() = runTest(main) {
        val vm = viewModel(FakeMediaDao(), gallery = listOf(wire(42)))
        val seen = collect(vm)
        runCurrent()
        vm.onAccessAnswer(rationaleBefore = true, rationaleAfter = false)
        runCurrent()
        assertEquals(ViewerUiState.NeedsAccess(AccessDialog.Blocked), seen.last())
        permissions.set(Access.Granted)
        vm.onResume()
        runCurrent()
        assertIs<ViewerUiState.Ready>(seen.last())
    }

    @Test
    fun aPictureThatCannotBeOpenedSaysSoUntilThePhotoChanges() = runTest(main) {
        val vm = viewModel(FakeMediaDao(), gallery = listOf(wire(42)), access = Access.Granted)
        val seen = collect(vm)
        runCurrent()
        vm.onPictureFailed((seen.last() as ViewerUiState.Ready).media)
        runCurrent()
        assertEquals(ViewerUiState.Unopenable, seen.last())
        source.publish(listOf(wire(42).copy(width = 200)))
        runCurrent()
        assertIs<ViewerUiState.Ready>(seen.last())
    }

    @Test
    fun comingBackTriesToOpenThePictureAgain() = runTest(main) {
        val vm = viewModel(FakeMediaDao(), gallery = listOf(wire(42)), access = Access.Granted)
        val seen = collect(vm)
        runCurrent()
        vm.onPictureFailed((seen.last() as ViewerUiState.Ready).media)
        runCurrent()
        vm.onResume()
        runCurrent()
        assertIs<ViewerUiState.Ready>(seen.last())
    }

    @Test
    fun withoutAccessAPictureThatFailedAsksForAccess() = runTest(main) {
        val vm = viewModel(FakeMediaDao(), gallery = listOf(wire(42)), access = Access.Granted)
        val seen = collect(vm)
        runCurrent()
        vm.onPictureFailed((seen.last() as ViewerUiState.Ready).media)
        permissions.set(Access.NeedsPermission)
        runCurrent()
        assertEquals(NEEDS_ACCESS, seen.last())
    }

    private fun TestScope.viewModel(
        dao: FakeMediaDao,
        gallery: List<MediaWire> = emptyList(),
        access: Access = Access.NeedsPermission,
        listed: Boolean = false,
    ): ViewerViewModel {
        permissions.set(access)
        source.publish(gallery)
        val indexer = MediaIndexer(source, dao, permissions, main, backgroundScope) { it is SQLException }
        val repository = MediaRepository(dao, FakeShownVersionDao(), indexer, main) { it is SQLException }
        if (listed) {
            val grid = backgroundScope.launch { repository.all.collect {} }
            runCurrent()
            grid.cancel()
        }
        return ViewerViewModel(Route.Viewer(MediaId(42)), repository, indexer, permissions)
    }

    private fun TestScope.collect(vm: ViewerViewModel): List<ViewerUiState> {
        val seen = mutableListOf<ViewerUiState>()
        backgroundScope.launch { vm.state.collect { seen += it } }
        return seen
    }

    private fun row(id: Long) = MediaRow(id, "content://media/external/images/media/$id", 100, 100, 0, 0, "image/jpeg", null)

    private fun wire(id: Long) = MediaWire(id, "content://media/external/images/media/$id", 100, 100, 0, 0, "image/jpeg", null)

    private companion object {
        val NEEDS_ACCESS = ViewerUiState.NeedsAccess(AccessDialog.Expected)
    }
}
