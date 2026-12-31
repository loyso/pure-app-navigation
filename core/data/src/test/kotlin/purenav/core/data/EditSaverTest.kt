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
import purenav.core.db.ShownVersionRow
import purenav.core.db.toRow
import purenav.core.model.CropFrame
import purenav.core.model.EditOperation
import purenav.core.model.MediaId
import purenav.core.model.MediaWire
import purenav.core.testing.FakeMediaSource
import purenav.core.testing.FakePermissionStatus
import purenav.core.testing.FakePhotoCopies

@OptIn(ExperimentalCoroutinesApi::class)
class EditSaverTest {
    private val original = wire(7, "IMG_7.jpg")
    private var stored = listOf(original)
    private val gallery = FakeMediaSource(stored)
    private val copies = FakePhotoCopies(onDeleted = { id -> galleryBecomes(stored.filter { it.id != id }) }) { id, place -> galleryBecomes(stored + wire(id, place.name)) }
    private val dispatcher = StandardTestDispatcher()
    private val database = inMemoryDatabase(dispatcher)
    private val errors = DatabaseErrors { false }
    private val continuations = ContinuationStore(database.editDraftDao(), copies, errors)
    private val shownVersions = database.shownVersionDao()
    private val media = database.mediaDao()
    private val draft = EditDraft(MediaId(7), original.contentUri, 400, 300, EditOperation.Crop(CropFrame(0f, 0f, 0.5f, 0.5f)))

    private val neverAsked: suspend (ConsentRequest) -> Boolean = { error("Nobody needs to be asked") }
    private val dialog = object : ConsentRequest {}

    @Test
    fun undoneEditsOfAnEarlierInstallationGoWithTheUsersConsent() = runTest(dispatcher) {
        galleryBecomes(listOf(original, wire(8, "IMG_7_edit1.jpg"), wire(9, "IMG_7_edit2.jpg")))
        shownVersions.put(ShownVersionRow(7, edit = 0))
        copies.refusal = dialog
        assertTrue(saver().save(draft) { request -> true.also { assertEquals(dialog, request) }.also { copies.refusal = null } })
        assertEquals(listOf(8L, 9L), copies.deleted.map { it.substringAfterLast('/').toLong() })
    }

    @Test
    fun withoutConsentTheUndoneEditsLieBelowTheNewOne() = runTest(dispatcher) {
        galleryBecomes(listOf(original, wire(8, "IMG_7_edit1.jpg"), wire(9, "IMG_7_edit2.jpg")))
        shownVersions.put(ShownVersionRow(7, edit = 0))
        copies.refusal = dialog
        var questions = 0
        assertTrue(saver().save(draft) { questions++; false })
        runCurrent()
        assertEquals(1, questions)
        assertEquals(listOf(7L, 8L, 9L, 100L), media.versionsOf(7).map { it.id })
        assertEquals(100L, shownFile())
    }

    @Test
    fun aDialogThatNeverHelpsIsNotRepeatedForever() = runTest(dispatcher) {
        galleryBecomes(listOf(original, wire(8, "IMG_7_edit1.jpg"), wire(9, "IMG_7_edit2.jpg")))
        shownVersions.put(ShownVersionRow(7, edit = 0))
        copies.refusal = dialog
        var questions = 0
        assertTrue(saver().save(draft) { questions++; true })
        assertEquals(2, questions)
    }

    @Test
    fun aCopyThatTheGalleryNeverListsDoesNotHoldTheSaveUp() = runTest(dispatcher) {
        val unlisted = FakePhotoCopies()
        assertTrue(saver(copies = unlisted).save(draft, neverAsked))
        assertTrue(unlisted.all.values.single().isPublished)
    }

    @Test
    fun aNewEditAfterAnUndoReplacesTheUndoneOnes() = runTest(dispatcher) {
        galleryBecomes(listOf(original, wire(8, "IMG_7_edit1.jpg"), wire(9, "IMG_7_edit2.jpg"), wire(10, "IMG_7_edit3.jpg")))
        shownVersions.put(ShownVersionRow(7, edit = 1))
        val fromTheFirstEdit = draft.copy(contentUri = "content://media/external/images/media/8")
        continuations.begin(fromTheFirstEdit)
        assertTrue(saver().save(fromTheFirstEdit, neverAsked))
        runCurrent()
        assertEquals("IMG_7_edit4.jpg", copies.all.values.single().place.name)
        assertEquals(listOf(9L, 10L), copies.deleted.map { it.substringAfterLast('/').toLong() })
        assertEquals(setOf(7L, 8L, 100L), media.all().map { it.id }.toSet())
        assertEquals(100L, shownFile())
    }

    @Test
    fun aSaveThatEndedAfterPublishingStillRemovesTheUndoneEdits() = runTest(dispatcher) {
        val copy = checkNotNull(copies.create(CopyPlace(null, "DCIM/", "IMG_7_edit2.jpg")))
        copies.publish(copy)
        galleryBecomes(listOf(original, wire(8, "IMG_7_edit1.jpg"), wire(100, "IMG_7_edit2.jpg")))
        shownVersions.put(ShownVersionRow(7, edit = 0))
        assertTrue(saver().wasSavedBefore(draft.copy(copy = copy), neverAsked))
        assertEquals(listOf("content://media/external/images/media/8"), copies.deleted.toList())
        assertEquals(100L, shownFile())
    }

    @Test
    fun aSavedCopyIsPublishedNotedAndInTheTable() = runTest(dispatcher) {
        continuations.begin(draft)
        assertTrue(saver().save(draft, neverAsked))
        val (address, copy) = copies.all.entries.single()
        assertEquals(FakePhotoCopies.Copy(CopyPlace(null, "DCIM/", "IMG_7_edit1.jpg"), draft.operation, isPublished = true), copy)
        assertEquals(address, continuations.find(MediaId(7))?.copy)
        assertTrue(saver().wasSavedBefore(checkNotNull(continuations.find(MediaId(7))), neverAsked))
        assertEquals(setOf(7L, 100L), media.all().map { it.id }.toSet())
    }

    @Test
    fun aFailedCopyLeavesNothingBehind() = runTest(dispatcher) {
        continuations.begin(draft)
        copies.canWrite = false
        assertFalse(saver().save(draft, neverAsked))
        assertEquals(0, copies.all.size)
        assertEquals(draft, continuations.find(MediaId(7)))
        copies.canCreate = false
        assertFalse(saver().save(draft, neverAsked))
    }

    @Test
    fun aSaveThatEndedBeforePublishingStartsOver() = runTest(dispatcher) {
        continuations.begin(draft)
        copies.beforePublishing = { awaitCancellation() }
        val save = backgroundScope.launch { saver().save(draft, neverAsked) }
        runCurrent()
        save.cancel()
        val found = checkNotNull(continuations.find(MediaId(7)))
        assertEquals(copies.all.keys.single(), found.copy)
        assertFalse(saver().wasSavedBefore(found, neverAsked))
        assertEquals(0, copies.all.size)
        assertNull(continuations.find(MediaId(7))?.copy)
    }

    @Test
    fun aDraftWithoutACopyWasNotSaved() = runTest(dispatcher) {
        assertFalse(saver().wasSavedBefore(draft, neverAsked))
    }

    @Test
    fun aPublishedCopyIsSavedEvenIfTheGalleryCannotBeRead() = runTest(dispatcher) {
        media.replaceSnapshot(listOf(original.toRow()))
        val unreadable = FakeMediaSource(initial = null).apply { fail() }
        val published = FakePhotoCopies()
        assertTrue(saver(unreadable, published).save(draft, neverAsked))
        assertTrue(published.all.values.single().isPublished)
    }

    private suspend fun shownFile() = idOf(media.observeAll().first().single().contentUri)

    private fun galleryBecomes(photos: List<MediaWire>) {
        stored = photos
        gallery.publish(photos)
    }

    private fun TestScope.saver(source: MediaSource = gallery, copies: PhotoCopies = this@EditSaverTest.copies): EditSaver {
        val indexer = MediaIndexer(source, media, FakePermissionStatus(Access.Granted), StandardTestDispatcher(testScheduler), backgroundScope, errors)
        indexer.ensureStarted()
        runCurrent()
        val repository = MediaRepository(media, indexer, StandardTestDispatcher(testScheduler), errors)
        return EditSaver(continuations, copies, repository, EditHistory(shownVersions, repository, errors))
    }

    private fun wire(id: Long, name: String) =
        MediaWire(id, "content://media/external/images/media/$id", 400, 300, 0, 0, "image/jpeg", null, name, "DCIM/")
}
