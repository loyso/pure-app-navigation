package purenav.core.data

import kotlin.coroutines.CoroutineContext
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
import purenav.core.testing.FakeMediaDao
import purenav.core.testing.FakeMediaSource
import purenav.core.testing.FakePermissionStatus
import purenav.core.testing.FakeShownVersionDao

@OptIn(ExperimentalCoroutinesApi::class)
class MediaRepositoryTest {
    private val source = FakeMediaSource(listOf(wire(1, dateTakenMs = 10), wire(2, dateTakenMs = 20)))
    private val shownVersions = FakeShownVersionDao()
    private val dao = FakeMediaDao(shownVersions = shownVersions)
    private val permissions = FakePermissionStatus(Access.Granted)

    @Test
    fun oneReachesThePhotoWithoutAnyGrid() = runTest {
        val photo = collected(repository().one(MediaId(2)))
        runCurrent()
        assertEquals(MediaId(2), (photo.last() as PhotoLookup.Found).media.id)
    }

    @Test
    fun allIsNewestFirst() = runTest {
        val photos = collected(repository().all)
        runCurrent()
        assertEquals(listOf(MediaId(2), MediaId(1)), photos.last().photos.map { it.id })
    }

    @Test
    fun aPhotoOnceListedIsKnownAtOnce() = runTest {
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
    fun allSaysWithWhichAccessItWasRead() = runTest {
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
    fun rowsArriveAsMediaDataWithRotationApplied() = runTest {
        source.publish(listOf(wire(1, width = 400, height = 300, orientation = 90)))
        val photo = collected(repository().one(MediaId(1)))
        runCurrent()
        val data = (photo.last() as PhotoLookup.Found).media
        assertEquals(300 to 400, data.width to data.height)
    }

    @Test
    fun aPhotoAndItsEditsAreOnePhotoWithTheNewestPicture() = runTest {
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
    fun anOpenPhotoShowsANewEditAndLosesADeletedOne() = runTest {
        source.publish(listOf(named(1, "IMG_1.jpg")))
        val photo = collected(repository().one(MediaId(1)))
        runCurrent()
        source.publish(listOf(named(1, "IMG_1.jpg"), named(2, "IMG_1_edit1.jpg")))
        runCurrent()
        source.publish(listOf(named(1, "IMG_1.jpg")))
        runCurrent()
        assertEquals(listOf(1, 2, 1), photo.map { (it as PhotoLookup.Found).media.versions })
    }

    @Test
    fun aPhotoTheGalleryDoesNotHaveIsMissing() = runTest {
        val photo = collected(repository().one(MediaId(99)))
        runCurrent()
        assertEquals(PhotoLookup.Missing(Access.Granted), photo.last())
    }

    @Test
    fun aMissingPhotoWaitsForTheFirstIndex() = runTest {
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
    fun aStoredPhotoIsAnsweredBeforeTheFirstIndex() = runTest {
        permissions.set(Access.NeedsPermission)
        dao.replaceSnapshot(listOf(wire(1).toRow()))
        val photo = collected(repository().one(MediaId(1)))
        runCurrent()
        assertEquals(listOf(MediaId(1)), photo.map { (it as PhotoLookup.Found).media.id })
    }

    @Test
    fun aPhotoTheFirstIndexDoesNotFindIsMissing() = runTest {
        permissions.set(Access.NeedsPermission)
        val photo = collected(repository().one(MediaId(99)))
        runCurrent()
        permissions.set(Access.Granted)
        runCurrent()
        assertEquals(listOf(PhotoLookup.WaitingForIndex, PhotoLookup.Missing(Access.Granted)), photo)
    }

    @Test
    fun aPhotoPickedLaterIsFound() = runTest {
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
    fun aDatabaseThatCannotBeOpenedHoldsNothingUntilASnapshotIsStored() = runTest {
        permissions.set(Access.Granted)
        source.publish(listOf(wire(1)))
        dao.readFailure = DatabaseIsFull()
        dao.storeFailure = DatabaseIsFull()
        val repository = repository()
        val all = collected(repository.all)
        val photo = collected(repository.one(MediaId(1)))
        runCurrent()
        assertEquals(listOf(StoredPhotos(emptyList(), indexedWith = null)), all)
        assertEquals(listOf<PhotoLookup>(PhotoLookup.WaitingForIndex), photo)
        dao.readFailure = null
        dao.storeFailure = null
        source.refresh()
        runCurrent()
        assertEquals(listOf(MediaId(1)), all.last().photos.map { it.id })
        assertEquals(MediaId(1), (photo.last() as PhotoLookup.Found).media.id)
    }

    @Test
    fun manyReadersStartTheIndexerOnce() = runTest {
        val repository = repository()
        collected(repository.all)
        collected(repository.one(MediaId(1)))
        collected(repository.one(MediaId(2)))
        runCurrent()
        assertEquals(1, dao.replaceCount)
    }

    @Test
    fun nothingIsIndexedUntilSomeoneReads() = runTest {
        val repository = repository()
        runCurrent()
        assertEquals(0, dao.replaceCount)
        collected(repository.all)
        runCurrent()
        assertEquals(1, dao.replaceCount)
    }

    @Test
    fun stacksAreBuiltInTheBackground() = runTest {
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

    private fun TestScope.repository(background: CoroutineDispatcher = StandardTestDispatcher(testScheduler)) = MediaRepository(
        dao,
        shownVersions,
        MediaIndexer(source, dao, permissions, StandardTestDispatcher(testScheduler), backgroundScope) { it is DatabaseIsFull },
        background,
    ) { it is DatabaseIsFull }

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

    private class DatabaseIsFull : RuntimeException()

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
