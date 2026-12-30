package purenav.core.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest
import purenav.core.model.CropFrame
import purenav.core.model.EditOperation
import purenav.core.model.MediaId
import purenav.core.testing.FakeEditDraftDao
import purenav.core.testing.FakePhotoCopies

class ContinuationStoreTest {
    private val dao = FakeEditDraftDao()
    private val copies = FakePhotoCopies()
    private val store = ContinuationStore(dao, copies) { it is DatabaseIsFull }
    private val draft = EditDraft(MediaId(7), "content://media/external/images/media/7", 400, 300, EditOperation.Crop(CropFrame.WholePhoto))
    private val crop = EditOperation.Crop(CropFrame(0.25f, 0f, 0.75f, 0.5f))

    @Test
    fun aDraftThatIsNotKeptTakesItsUnfinishedCopyAlong() = runTest {
        val unfinished = checkNotNull(copies.create(CopyPlace(null, "DCIM/", "a_edit1.jpg")))
        val finished = checkNotNull(copies.create(CopyPlace(null, "DCIM/", "b_edit1.jpg")))
        copies.publish(finished)
        store.begin(draft)
        store.noteCopy(MediaId(7), unfinished)
        store.begin(draft.copy(photo = MediaId(8), copy = finished))
        assertEquals(unfinished, store.find(MediaId(7))?.copy)
        store.keepOnly(emptyList())
        assertEquals(setOf(finished), copies.all.keys)
        assertNull(store.find(MediaId(8)))
    }

    @Test
    fun aDraftComesBackAsItWasLastChanged() = runTest {
        store.begin(draft)
        assertEquals(draft, store.find(MediaId(7)))
        store.change(MediaId(7), crop)
        assertEquals(draft.copy(operation = crop), store.find(MediaId(7)))
    }

    @Test
    fun theStoredTextOfACropStaysReadable() = runTest {
        store.begin(draft.copy(operation = crop))
        assertEquals("""{"type":"crop","frame":{"left":0.25,"top":0.0,"right":0.75,"bottom":0.5}}""", dao.rows.single().operation)
    }

    @Test
    fun draftsThatAreNotKeptAreGone() = runTest {
        store.begin(draft)
        store.begin(draft.copy(photo = MediaId(8)))
        store.keepOnly(listOf(MediaId(8)))
        assertNull(store.find(MediaId(7)))
        assertEquals(MediaId(8), store.find(MediaId(8))?.photo)
    }

    @Test
    fun aFullDatabaseHoldsNoDraftAndEndsNothing() = runTest {
        dao.failure = DatabaseIsFull()
        store.begin(draft)
        store.change(MediaId(7), crop)
        store.keepOnly(emptyList())
        assertNull(store.find(MediaId(7)))
    }

    @Test
    fun anyOtherErrorIsNotHidden() = runTest {
        dao.failure = IllegalStateException()
        assertFailsWith<IllegalStateException> { store.find(MediaId(7)) }
    }

    private class DatabaseIsFull : RuntimeException()
}
