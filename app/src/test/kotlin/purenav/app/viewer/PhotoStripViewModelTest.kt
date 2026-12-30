package purenav.app.viewer

import android.database.SQLException
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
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
import purenav.core.data.MediaIndexer
import purenav.core.data.MediaRepository
import purenav.core.model.MediaId
import purenav.core.model.MediaWire
import purenav.core.nav.Route
import purenav.core.testing.FakeMediaDao
import purenav.core.testing.FakeMediaSource
import purenav.core.testing.FakePermissionStatus

@OptIn(ExperimentalCoroutinesApi::class)
class PhotoStripViewModelTest {
    private val main = StandardTestDispatcher()
    private val gallery = FakeMediaSource(initial = null)
    private val permissions = FakePermissionStatus(Access.Granted)

    @BeforeTest
    fun setMain() {
        Dispatchers.setMain(main)
    }

    @AfterTest
    fun resetMain() {
        Dispatchers.resetMain()
    }

    @Test
    fun theFirstPhotoStandsAloneUntilTheListArrives() = runTest(main) {
        val seen = collect(viewModel(first = 2))
        runCurrent()
        gallery.publish(photos(1, 2, 3))
        runCurrent()
        assertEquals(listOf(ids(2), ids(3, 2, 1)), seen)
    }

    @Test
    fun aPhotoDeletedInViewStaysUntilAnotherIsShown() = runTest(main) {
        gallery.publish(photos(1, 2, 3))
        val vm = viewModel(first = 2)
        val seen = collect(vm)
        runCurrent()
        gallery.publish(photos(1, 3))
        runCurrent()
        assertEquals(ids(3, 2, 1), seen.last())
        vm.onShown(MediaId(1))
        runCurrent()
        assertEquals(ids(3, 1), seen.last())
    }

    @Test
    fun withoutAccessThePhotoStandsAloneUntilAccessIsBack() = runTest(main) {
        gallery.publish(photos(1, 2, 3))
        val seen = collect(viewModel(first = 2))
        runCurrent()
        permissions.set(Access.NeedsPermission)
        runCurrent()
        assertEquals(ids(2), seen.last())
        permissions.set(Access.Granted)
        runCurrent()
        assertEquals(ids(3, 2, 1), seen.last())
    }

    @Test
    fun aLinkToAPhotoThatIsNotStoredStandsAlone() = runTest(main) {
        gallery.publish(photos(1, 2, 3))
        val vm = viewModel(first = 2)
        val seen = collect(vm)
        runCurrent()
        vm.onShown(MediaId(9))
        runCurrent()
        assertEquals(ids(9), seen.last())
        assertFalse(vm.state.value.isStored)
    }

    @Test
    fun knowsWhetherThePhotoIsStoredAndMayBeSeen() = runTest(main) {
        val vm = viewModel(first = 2)
        collect(vm)
        runCurrent()
        assertFalse(vm.state.value.isStored)
        gallery.publish(photos(1, 2))
        runCurrent()
        assertTrue(vm.state.value.isStored)
        permissions.set(Access.NeedsPermission)
        runCurrent()
        assertFalse(vm.state.value.isStored)
    }

    private fun TestScope.viewModel(first: Long): PhotoStripViewModel {
        val dao = FakeMediaDao()
        val indexer = MediaIndexer(gallery, dao, permissions, main, backgroundScope) { it is SQLException }
        return PhotoStripViewModel(Route.Viewer(MediaId(first)), MediaRepository(dao, indexer) { it is SQLException }, permissions)
    }

    private fun TestScope.collect(vm: PhotoStripViewModel): List<List<MediaId>> {
        val seen = mutableListOf<List<MediaId>>()
        backgroundScope.launch { vm.state.collect { seen += it.photos } }
        return seen
    }

    private fun ids(vararg values: Long) = values.map(::MediaId)

    private fun photos(vararg ids: Long) =
        ids.map { MediaWire(it, "content://media/external/images/media/$it", 100, 100, 0, it, "image/jpeg", null) }
}
