package purenav.core.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import purenav.core.model.MediaId
import purenav.core.model.MediaWire
import purenav.core.testing.FakeMediaDao
import purenav.core.testing.FakeMediaSource
import purenav.core.testing.FakePermissionStatus
import purenav.core.testing.FakeShownVersionDao

@OptIn(ExperimentalCoroutinesApi::class)
class EditHistoryTest {
    private val photo = MediaId(7)
    private val gallery = FakeMediaSource(listOf(wire(7, "IMG_7.jpg"), wire(8, "IMG_7_edit1.jpg"), wire(9, "IMG_7_edit2.jpg")))
    private val shownVersions = FakeShownVersionDao()

    @Test
    fun theNewestVersionNeedsNoRow() = runTest {
        val repository = repository()
        val history = history(repository)
        repeat(2) { history.undo(photo) }
        assertEquals(0, repository.stackOf(photo)?.version)
        repeat(3) { history.redo(photo) }
        assertEquals(2, repository.stackOf(photo)?.version)
        assertEquals(emptyList(), shownVersions.observeAll().first())
    }

    @Test
    fun aFullDatabaseLeavesTheVersionAsItWas() = runTest {
        val repository = repository()
        shownVersions.failure = IllegalStateException("full")
        history(repository).undo(photo)
        assertEquals(2, repository.stackOf(photo)?.version)
    }

    private fun history(repository: MediaRepository) = EditHistory(shownVersions, repository) { it is IllegalStateException }

    private fun TestScope.repository(): MediaRepository {
        val media = FakeMediaDao(shownVersions = shownVersions)
        val indexer = MediaIndexer(gallery, media, FakePermissionStatus(Access.Granted), StandardTestDispatcher(testScheduler), backgroundScope) { false }
        indexer.ensureStarted()
        runCurrent()
        return MediaRepository(media, shownVersions, indexer, StandardTestDispatcher(testScheduler)) { false }
    }

    private fun wire(id: Long, name: String) =
        MediaWire(id, "content://media/external/images/media/$id", 400, 300, 0, 0, "image/jpeg", null, name, "DCIM/")
}
