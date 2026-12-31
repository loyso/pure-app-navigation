package purenav.core.data

import androidx.sqlite.SQLiteException
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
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
import purenav.core.testing.FailingDriver
import purenav.core.testing.FakeMediaSource
import purenav.core.testing.FakePermissionStatus

@OptIn(ExperimentalCoroutinesApi::class)
class MediaIndexerTest {
    private val source = FakeMediaSource(listOf(wire(1)))
    private val dispatcher = StandardTestDispatcher()
    private val driver = FailingDriver(BundledSQLiteDriver())
    private val errors = DatabaseErrors { it is SQLiteException }
    private val dao = inMemoryDatabase(dispatcher, driver).mediaDao()
    private val permissions = FakePermissionStatus(Access.NeedsPermission)

    @Test
    fun indexesNothingWithoutAccess() = runTest(dispatcher) {
        indexer().ensureStarted()
        runCurrent()
        assertTrue(ids().isEmpty())
    }

    @Test
    fun indexesOnceAccessIsGranted() = runTest(dispatcher) {
        indexer().ensureStarted()
        runCurrent()
        permissions.set(Access.Granted)
        runCurrent()
        assertEquals(listOf(1L), ids())
    }

    @Test
    fun isIndexedOnlyAfterTheFirstSnapshotIsStored() = runTest(dispatcher) {
        val indexer = indexer()
        indexer.ensureStarted()
        runCurrent()
        assertNull(indexer.indexedWith.value)
        permissions.set(Access.Granted)
        runCurrent()
        assertEquals(Access.Granted, indexer.indexedWith.value)
    }

    @Test
    fun partialAccessAlsoIndexes() = runTest(dispatcher) {
        permissions.set(Access.Partial)
        indexer().ensureStarted()
        runCurrent()
        assertEquals(listOf(1L), ids())
    }

    @Test
    fun followsInsertUpdateAndDeleteInTheGallery() = runTest(dispatcher) {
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
    fun refreshAsksTheGalleryAgain() = runTest(dispatcher) {
        permissions.set(Access.Granted)
        val indexer = indexer()
        indexer.ensureStarted()
        runCurrent()
        indexer.refresh()
        runCurrent()
        assertEquals(2, source.readCount)
    }

    @Test
    fun aFailedReadChangesNothingStoredAndAskingAgainClearsIt() = runTest(dispatcher) {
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
    fun aSnapshotThatCannotBeStoredChangesNothingAndTheNextOneIsStored() = runTest(dispatcher) {
        permissions.set(Access.Granted)
        val indexer = indexer()
        indexer.ensureStarted()
        runCurrent()
        driver.fail(SQLiteException("full"), STORING)
        source.publish(listOf(wire(1), wire(2)))
        runCurrent()
        assertEquals(IndexFailure.Storing, indexer.failure.value)
        assertEquals(listOf(1L), ids())
        driver.work()
        source.publish(listOf(wire(2)))
        runCurrent()
        assertNull(indexer.failure.value)
        assertEquals(listOf(2L), ids())
    }

    @Test
    fun nothingCountsAsIndexedWhenTheFirstSnapshotCannotBeStored() = runTest(dispatcher) {
        permissions.set(Access.Granted)
        driver.fail(SQLiteException("full"), STORING)
        val indexer = indexer()
        indexer.ensureStarted()
        runCurrent()
        assertNull(indexer.indexedWith.value)
    }

    @Test
    fun anErrorThatIsNotTheDatabasesIsNotHidden() = runTest(dispatcher) {
        permissions.set(Access.Granted)
        driver.fail(IllegalStateException("a mistake"), STORING)
        val uncaught = mutableListOf<Throwable>()
        val scope = CoroutineScope(StandardTestDispatcher(testScheduler) + SupervisorJob() + CoroutineExceptionHandler { _, error -> uncaught += error })
        val indexer = MediaIndexer(source, dao, permissions, StandardTestDispatcher(testScheduler), scope, errors)
        indexer.ensureStarted()
        runCurrent()
        assertEquals(listOf("a mistake"), uncaught.map { it.message })
        assertNull(indexer.failure.value)
    }

    @Test
    fun aGalleryThatMayNotBeReadLeavesTheStoredPhotos() = runTest(dispatcher) {
        permissions.set(Access.Granted)
        val indexer = indexer()
        indexer.index()
        permissions.set(Access.NeedsPermission)
        source.publish(emptyList())
        indexer.index()
        assertEquals(listOf(1L), ids())
    }

    @Test
    fun aReadThatWasAskedForHasBeenStoredWhenItReturns() = runTest(dispatcher) {
        permissions.set(Access.Granted)
        val indexer = indexer()
        indexer.ensureStarted()
        runCurrent()
        source.publish(listOf(wire(1), wire(2)))
        indexer.index()
        assertEquals(setOf(1L, 2L), ids().toSet())
    }

    @Test
    fun ensureStartedTwiceStartsOneCollector() = runTest(dispatcher) {
        permissions.set(Access.Granted)
        val indexer = indexer()
        val first = indexer.ensureStarted()
        val second = indexer.ensureStarted()
        runCurrent()
        assertSame(first, second)
        assertEquals(1, source.collectors)
    }

    private fun TestScope.indexer() =
        MediaIndexer(source, dao, permissions, StandardTestDispatcher(testScheduler), backgroundScope, errors)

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

    private companion object {
        const val STORING = "INTO `media`"
    }
}
