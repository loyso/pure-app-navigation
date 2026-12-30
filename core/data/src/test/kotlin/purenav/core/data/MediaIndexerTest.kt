package purenav.core.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import purenav.core.model.MediaWire
import purenav.core.testing.FakeMediaDao
import purenav.core.testing.FakeMediaSource
import purenav.core.testing.FakePermissionStatus

@OptIn(ExperimentalCoroutinesApi::class)
class MediaIndexerTest {
    private val source = FakeMediaSource(listOf(wire(1)))
    private val dao = FakeMediaDao()
    private val permissions = FakePermissionStatus(Access.NeedsPermission)

    @Test
    fun indexesNothingWithoutAccess() = runTest {
        indexer().ensureStarted()
        runCurrent()
        assertTrue(ids().isEmpty())
        assertEquals(0, dao.replaceCount)
    }

    @Test
    fun indexesOnceAccessIsGranted() = runTest {
        indexer().ensureStarted()
        runCurrent()
        permissions.set(Access.Granted)
        runCurrent()
        assertEquals(listOf(1L), ids())
    }

    @Test
    fun isIndexedOnlyAfterTheFirstSnapshotIsStored() = runTest {
        val indexer = indexer()
        indexer.ensureStarted()
        runCurrent()
        assertNull(indexer.indexedWith.value)
        permissions.set(Access.Granted)
        runCurrent()
        assertEquals(Access.Granted, indexer.indexedWith.value)
        assertEquals(1, dao.replaceCount)
    }

    @Test
    fun partialAccessAlsoIndexes() = runTest {
        permissions.set(Access.Partial)
        indexer().ensureStarted()
        runCurrent()
        assertEquals(listOf(1L), ids())
    }

    @Test
    fun followsInsertUpdateAndDeleteInTheGallery() = runTest {
        permissions.set(Access.Granted)
        indexer().ensureStarted()
        runCurrent()
        source.publish(listOf(wire(1, width = 50), wire(2)))
        runCurrent()
        source.publish(listOf(wire(2), wire(3)))
        runCurrent()
        assertEquals(setOf(2L, 3L), ids().toSet())
        source.publish(listOf(wire(2, width = 640), wire(3)))
        runCurrent()
        assertEquals(640, dao.observe(2).first()?.width)
    }

    @Test
    fun refreshAsksTheGalleryAgain() = runTest {
        permissions.set(Access.Granted)
        val indexer = indexer()
        indexer.ensureStarted()
        runCurrent()
        indexer.refresh()
        runCurrent()
        assertEquals(1, source.refreshCount)
        assertEquals(2, dao.replaceCount)
    }

    @Test
    fun aFailedReadChangesNothingStoredAndAskingAgainClearsIt() = runTest {
        permissions.set(Access.Granted)
        val indexer = indexer()
        indexer.ensureStarted()
        runCurrent()
        source.fail()
        runCurrent()
        assertEquals(IndexFailure.Reading, indexer.failure.value)
        assertEquals(Access.Granted, indexer.indexedWith.value)
        assertEquals(listOf(1L), ids())
        indexer.refresh()
        assertNull(indexer.failure.value)
        source.publish(listOf(wire(2)))
        runCurrent()
        assertNull(indexer.failure.value)
        assertEquals(listOf(2L), ids())
    }

    @Test
    fun aSnapshotThatCannotBeStoredChangesNothingAndTheNextOneIsStored() = runTest {
        permissions.set(Access.Granted)
        val indexer = indexer()
        indexer.ensureStarted()
        runCurrent()
        dao.storeFailure = DatabaseIsFull()
        source.publish(listOf(wire(1), wire(2)))
        runCurrent()
        assertEquals(IndexFailure.Storing, indexer.failure.value)
        assertEquals(listOf(1L), ids())
        dao.storeFailure = null
        source.publish(listOf(wire(2)))
        runCurrent()
        assertNull(indexer.failure.value)
        assertEquals(listOf(2L), ids())
    }

    @Test
    fun nothingCountsAsIndexedWhenTheFirstSnapshotCannotBeStored() = runTest {
        permissions.set(Access.Granted)
        dao.storeFailure = DatabaseIsFull()
        val indexer = indexer()
        indexer.ensureStarted()
        runCurrent()
        assertNull(indexer.indexedWith.value)
    }

    @Test
    fun anErrorThatIsNotTheDatabasesIsNotHidden() = runTest {
        permissions.set(Access.Granted)
        dao.storeFailure = IllegalStateException("a mistake")
        val uncaught = mutableListOf<Throwable>()
        val scope = CoroutineScope(StandardTestDispatcher(testScheduler) + SupervisorJob() + CoroutineExceptionHandler { _, error -> uncaught += error })
        val indexer = MediaIndexer(source, dao, permissions, StandardTestDispatcher(testScheduler), scope) { it is DatabaseIsFull }
        indexer.ensureStarted()
        runCurrent()
        assertEquals(listOf("a mistake"), uncaught.map { it.message })
        assertNull(indexer.failure.value)
    }

    @Test
    fun ensureStartedTwiceStartsOneCollector() = runTest {
        permissions.set(Access.Granted)
        val indexer = indexer()
        val first = indexer.ensureStarted()
        val second = indexer.ensureStarted()
        runCurrent()
        assertSame(first, second)
        assertEquals(1, dao.replaceCount)
    }

    private fun TestScope.indexer() =
        MediaIndexer(source, dao, permissions, StandardTestDispatcher(testScheduler), backgroundScope) { it is DatabaseIsFull }

    private suspend fun ids() = dao.observeAll().first().map { it.id }

    private fun wire(id: Long, width: Int = 100) = MediaWire(
        id = id,
        contentUri = "content://media/external/images/media/$id",
        width = width,
        height = 100,
        orientation = 0,
        dateTakenMs = 0,
        mimeType = "image/jpeg",
        volume = null,
    )

    private class DatabaseIsFull : RuntimeException()
}
