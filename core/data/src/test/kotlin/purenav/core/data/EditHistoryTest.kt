package purenav.core.data

import androidx.sqlite.SQLiteException
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import purenav.core.model.MediaId
import purenav.core.model.MediaWire
import purenav.core.testing.FailingDriver
import purenav.core.testing.FakeMediaSource
import purenav.core.testing.FakePermissionStatus

@OptIn(ExperimentalCoroutinesApi::class)
class EditHistoryTest {
    private val photo = MediaId(7)
    private val gallery = FakeMediaSource(listOf(wire(7, "IMG_7.jpg"), wire(8, "IMG_7_edit1.jpg"), wire(9, "IMG_7_edit2.jpg")))
    private val dispatcher = StandardTestDispatcher()
    private val driver = FailingDriver(BundledSQLiteDriver())
    private val errors = DatabaseErrors { it is SQLiteException }
    private val database = inMemoryDatabase(dispatcher, driver)

    @Test
    fun afterTheLastRedoANewerVersionIsShown() = runTest(dispatcher) {
        val repository = repository()
        val history = history(repository)
        repeat(2) { history.undo(photo) }
        assertEquals(0, repository.stackOf(photo)?.version)
        repeat(3) { history.redo(photo) }
        assertEquals(2, repository.stackOf(photo)?.version)
        gallery.publish(listOf(wire(7, "IMG_7.jpg"), wire(8, "IMG_7_edit1.jpg"), wire(9, "IMG_7_edit2.jpg"), wire(10, "IMG_7_edit3.jpg")))
        runCurrent()
        assertEquals(3, repository.stackOf(photo)?.version)
    }

    @Test
    fun aFullDatabaseLeavesTheVersionAsItWas() = runTest(dispatcher) {
        val repository = repository()
        driver.fail(SQLiteException("full"), "INTO `shown_version`")
        history(repository).undo(photo)
        assertEquals(2, repository.stackOf(photo)?.version)
    }

    private fun history(repository: MediaRepository) = EditHistory(database.shownVersionDao(), repository, errors)

    private fun TestScope.repository(): MediaRepository {
        val media = database.mediaDao()
        val indexer = MediaIndexer(gallery, media, FakePermissionStatus(Access.Granted), StandardTestDispatcher(testScheduler), backgroundScope, errors)
        indexer.ensureStarted()
        runCurrent()
        return MediaRepository(media, indexer, StandardTestDispatcher(testScheduler), errors)
    }

    private fun wire(id: Long, name: String) =
        MediaWire(id, "content://media/external/images/media/$id", 400, 300, 0, 0, "image/jpeg", null, name, "DCIM/")
}
