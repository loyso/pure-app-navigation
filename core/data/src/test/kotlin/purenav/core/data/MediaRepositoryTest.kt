package purenav.core.data

import kotlin.coroutines.CoroutineContext
import androidx.sqlite.SQLiteException
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import purenav.core.db.toRow
import purenav.core.model.MediaData
import purenav.core.model.MediaId
import purenav.core.model.MediaWire
import purenav.core.testing.FailingDriver
import purenav.core.testing.FakeMediaSource
import purenav.core.testing.FakePermissionStatus

@OptIn(ExperimentalCoroutinesApi::class)
class MediaRepositoryTest {
    private val source = FakeMediaSource(listOf(wire(1, dateTakenMs = 10), wire(2, dateTakenMs = 20)))
    private val dispatcher = StandardTestDispatcher()
    private val driver = FailingDriver(BundledSQLiteDriver())
    private val errors = DatabaseErrors { it is SQLiteException }
    private val dao = inMemoryDatabase(dispatcher, driver).mediaDao()
    private val permissions = FakePermissionStatus(Access.Granted)

    @Test
    fun oneReachesThePhotoWithoutAnyGrid() = runTest(dispatcher) {
        val photo = collected(repository().one(MediaId(2)))
        runCurrent()
        assertEquals(MediaId(2), (photo.last() as PhotoLookup.Found).media.id)
    }

    @Test
    fun allIsNewestFirst() = runTest(dispatcher) {
        val photos = collected(repository().all)
        runCurrent()
        assertEquals(listOf(MediaId(2), MediaId(1)), photos.last().photos.map { it.id })
    }

    @Test
    fun aPhotoOnceListedIsKnownAtOnce() = runTest(dispatcher) {
        val repository = repository()
        assertEquals(null, repository.alreadySeen(MediaId(2)))
        collected(repository.all)
        runCurrent()
        assertEquals(MediaId(2), repository.alreadySeen(MediaId(2))?.id)
        source.publish(listOf(wire(1)))
        runCurrent()
        assertEquals(null, repository.alreadySeen(MediaId(2)))
    }

    @Test
    fun allSaysWithWhichAccessItWasRead() = runTest(dispatcher) {
        permissions.set(Access.NeedsPermission)
        source.publish(emptyList())
        val stored = collected(repository().all)
        runCurrent()
        assertEquals(listOf(StoredPhotos(emptyList(), indexedWith = null)), stored)
        permissions.set(Access.Partial)
        runCurrent()
        assertEquals(StoredPhotos(emptyList(), indexedWith = Access.Partial), stored.last())
    }

    @Test
    fun rowsArriveAsMediaDataWithRotationApplied() = runTest(dispatcher) {
        source.publish(listOf(wire(1, width = 400, height = 300, orientation = 90)))
        val photo = collected(repository().one(MediaId(1)))
        runCurrent()
        val data = (photo.last() as PhotoLookup.Found).media
        assertEquals(300 to 400, data.width to data.height)
    }

    @Test
    fun aPhotoAndItsEditsAreOnePhotoWithTheNewestPicture() = runTest(dispatcher) {
        source.publish(listOf(named(1, "IMG_1.jpg"), named(2, "IMG_1_edit1.jpg"), named(3, "IMG_1_edit2.jpg")))
        val repository = repository()
        val all = collected(repository.all)
        val byOriginal = collected(repository.one(MediaId(1)))
        val byEdit = collected(repository.one(MediaId(2)))
        runCurrent()
        val photo = MediaData(MediaId(1), "content://media/external/images/media/3", 100, 100, 0, versions = 3)
        assertEquals(listOf(photo), all.last().photos)
        assertEquals(PhotoLookup.Found(photo), byOriginal.last())
        assertEquals(PhotoLookup.Found(photo), byEdit.last())
    }

    @Test
    fun anOpenPhotoShowsANewEditAndLosesADeletedOne() = runTest(dispatcher) {
        source.publish(listOf(named(1, "IMG_1.jpg")))
        val photo = collected(repository().one(MediaId(1)))
        runCurrent()
        source.publish(listOf(named(1, "IMG_1.jpg"), named(2, "IMG_1_edit1.jpg")))
        runCurrent()
        source.publish(listOf(named(1, "IMG_1.jpg")))
        runCurrent()
        assertEquals(listOf(1, 2, 1), photo.filterIsInstance<PhotoLookup.Found>().map { it.media.versions })
    }

    @Test
    fun aPhotoTheGalleryDoesNotHaveIsMissing() = runTest(dispatcher) {
        val photo = collected(repository().one(MediaId(99)))
        runCurrent()
        assertEquals(PhotoLookup.Missing(Access.Granted), photo.last())
    }

    @Test
    fun aMissingPhotoWaitsForTheFirstIndex() = runTest(dispatcher) {
        permissions.set(Access.NeedsPermission)
        val photo = collected(repository().one(MediaId(2)))
        runCurrent()
        assertEquals(listOf<PhotoLookup>(PhotoLookup.WaitingForIndex), photo)
        permissions.set(Access.Granted)
        runCurrent()
        assertEquals(MediaId(2), (photo.last() as PhotoLookup.Found).media.id)
        assertEquals(2, photo.size)
    }

    @Test
    fun aStoredPhotoIsAnsweredBeforeTheFirstIndex() = runTest(dispatcher) {
        permissions.set(Access.NeedsPermission)
        dao.replaceSnapshot(listOf(wire(1).toRow()))
        val photo = collected(repository().one(MediaId(1)))
        runCurrent()
        assertEquals(listOf(MediaId(1)), photo.map { (it as PhotoLookup.Found).media.id })
    }

    @Test
    fun aPhotoTheFirstIndexDoesNotFindIsMissing() = runTest(dispatcher) {
        permissions.set(Access.NeedsPermission)
        val photo = collected(repository().one(MediaId(99)))
        runCurrent()
        permissions.set(Access.Granted)
        runCurrent()
        assertEquals(listOf(PhotoLookup.WaitingForIndex, PhotoLookup.Missing(Access.Granted)), photo)
    }

    @Test
    fun aPhotoPickedLaterIsFound() = runTest(dispatcher) {
        permissions.set(Access.Partial)
        source.publish(listOf(wire(1)))
        val photo = collected(repository().one(MediaId(2)))
        runCurrent()
        assertEquals(PhotoLookup.Missing(Access.Partial), photo.last())
        source.publish(listOf(wire(1), wire(2)))
        runCurrent()
        assertEquals(MediaId(2), (photo.last() as PhotoLookup.Found).media.id)
    }

    @Test
    fun aDatabaseThatCannotBeOpenedHoldsNothingUntilASnapshotIsStored() = runTest(dispatcher) {
        permissions.set(Access.Granted)
        source.publish(listOf(wire(1)))
        driver.fail(SQLiteException("no database"))
        val indexer = indexer()
        val repository = repository(indexer = indexer)
        val all = collected(repository.all)
        val photo = collected(repository.one(MediaId(1)))
        runCurrent()
        assertEquals(listOf(StoredPhotos(emptyList(), indexedWith = null)), all)
        assertEquals(listOf<PhotoLookup>(PhotoLookup.WaitingForIndex), photo)
        driver.work()
        indexer.refresh()
        runCurrent()
        assertEquals(listOf(MediaId(1)), all.last().photos.map { it.id })
        assertEquals(MediaId(1), (photo.last() as PhotoLookup.Found).media.id)
    }

    @Test
    fun manyReadersStartTheIndexerOnce() = runTest(dispatcher) {
        val repository = repository()
        collected(repository.all)
        collected(repository.one(MediaId(1)))
        collected(repository.one(MediaId(2)))
        runCurrent()
        assertEquals(1, source.collectors)
    }

    @Test
    fun nothingIsIndexedUntilSomeoneReads() = runTest(dispatcher) {
        val repository = repository()
        runCurrent()
        assertEquals(0, source.collectors)
        collected(repository.all)
        runCurrent()
        assertEquals(1, source.collectors)
    }

    @Test
    fun stacksAreBuiltInTheBackground() = runTest(dispatcher) {
        val background = HeldBack()
        val repository = repository(background)
        val all = collected(repository.all)
        val photo = collected(repository.one(MediaId(1)))
        runCurrent()
        assertEquals(0, all.size + photo.size)
        repeat(ROUNDS_BETWEEN_THE_TWO) {
            background.run()
            runCurrent()
        }
        assertEquals(listOf(MediaId(2), MediaId(1)), all.last().photos.map { it.id })
        assertEquals(MediaId(1), (photo.last() as PhotoLookup.Found).media.id)
    }

    private fun TestScope.repository(background: CoroutineDispatcher = StandardTestDispatcher(testScheduler), indexer: MediaIndexer = indexer()) =
        MediaRepository(dao, indexer, background, errors)

    private fun TestScope.indexer() = MediaIndexer(source, dao, permissions, StandardTestDispatcher(testScheduler), backgroundScope, errors)

    private companion object {
        const val ROUNDS_BETWEEN_THE_TWO = 5
    }

    private class HeldBack : CoroutineDispatcher() {
        private val waiting = ArrayDeque<Runnable>()

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            waiting += block
        }

        fun run() {
            while (waiting.isNotEmpty()) waiting.removeFirst().run()
        }
    }

    private fun <T> TestScope.collected(flow: Flow<T>): List<T> {
        val seen = mutableListOf<T>()
        backgroundScope.launch { flow.collect { seen += it } }
        return seen
    }

    private fun named(id: Long, name: String) = wire(id).copy(displayName = name, folder = "DCIM/Camera/")

    private fun wire(id: Long, width: Int = 100, height: Int = 100, orientation: Int = 0, dateTakenMs: Long = 0) =
        MediaWire(
            id = id,
            contentUri = "content://media/external/images/media/$id",
            width = width,
            height = height,
            orientation = orientation,
            dateTakenMs = dateTakenMs,
            mimeType = "image/jpeg",
            volume = null,
        )
}
