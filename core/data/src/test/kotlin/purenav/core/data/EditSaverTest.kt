package purenav.core.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import purenav.core.db.toRow
import purenav.core.model.CropFrame
import purenav.core.model.EditOperation
import purenav.core.model.MediaId
import purenav.core.model.MediaWire
import purenav.core.testing.FakeEditDraftDao
import purenav.core.testing.FakeMediaDao
import purenav.core.testing.FakeMediaSource
import purenav.core.testing.FakePermissionStatus
import purenav.core.testing.FakePhotoCopies

@OptIn(ExperimentalCoroutinesApi::class)
class EditSaverTest {
    private val original = wire(7, "IMG_7.jpg")
    private val gallery = FakeMediaSource(listOf(original))
    private val copies = FakePhotoCopies { id, place -> gallery.publish(listOf(original, wire(id, place.name))) }
    private val continuations = ContinuationStore(FakeEditDraftDao(), copies) { false }
    private val media = FakeMediaDao()
    private val draft = EditDraft(MediaId(7), original.contentUri, 400, 300, EditOperation.Crop(CropFrame(0f, 0f, 0.5f, 0.5f)))

    @Test
    fun aSavedCopyIsPublishedNotedAndInTheTable() = runTest {
        continuations.begin(draft)
        assertTrue(saver().save(draft))
        val (address, copy) = copies.all.entries.single()
        assertEquals(FakePhotoCopies.Copy(CopyPlace(null, "DCIM/", "IMG_7_edit1.jpg"), draft.operation, isPublished = true), copy)
        assertEquals(address, continuations.find(MediaId(7))?.copy)
        assertTrue(saver().wasSavedBefore(checkNotNull(continuations.find(MediaId(7)))))
        assertEquals(setOf(7L, 100L), media.observeAll().first().map { it.id }.toSet())
    }

    @Test
    fun aFailedCopyLeavesNothingBehind() = runTest {
        continuations.begin(draft)
        copies.canWrite = false
        assertFalse(saver().save(draft))
        assertEquals(0, copies.all.size)
        assertEquals(draft, continuations.find(MediaId(7)))
        copies.canCreate = false
        assertFalse(saver().save(draft))
    }

    @Test
    fun aSaveThatEndedBeforePublishingStartsOver() = runTest {
        continuations.begin(draft)
        copies.beforePublishing = { awaitCancellation() }
        val save = backgroundScope.launch { saver().save(draft) }
        runCurrent()
        save.cancel()
        val found = checkNotNull(continuations.find(MediaId(7)))
        assertEquals(copies.all.keys.single(), found.copy)
        assertFalse(saver().wasSavedBefore(found))
        assertEquals(0, copies.all.size)
        assertNull(continuations.find(MediaId(7))?.copy)
    }

    @Test
    fun aDraftWithoutACopyWasNotSaved() = runTest {
        assertFalse(saver().wasSavedBefore(draft))
    }

    @Test
    fun aPublishedCopyIsSavedEvenIfTheGalleryCannotBeRead() = runTest {
        media.replaceSnapshot(listOf(original.toRow()))
        val unreadable = FakeMediaSource(initial = null).apply { fail() }
        val published = FakePhotoCopies()
        assertTrue(saver(unreadable, published).save(draft))
        assertTrue(published.all.values.single().isPublished)
    }

    private fun TestScope.saver(source: MediaSource = gallery, copies: PhotoCopies = this@EditSaverTest.copies): EditSaver {
        val indexer = MediaIndexer(source, media, FakePermissionStatus(Access.Granted), StandardTestDispatcher(testScheduler), backgroundScope) { false }
        indexer.ensureStarted()
        runCurrent()
        return EditSaver(continuations, copies, MediaRepository(media, indexer) { false })
    }

    private fun wire(id: Long, name: String) =
        MediaWire(id, "content://media/external/images/media/$id", 400, 300, 0, 0, "image/jpeg", null, name, "DCIM/")
}
