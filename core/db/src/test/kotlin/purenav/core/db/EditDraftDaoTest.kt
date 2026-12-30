package purenav.core.db

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.runBlocking

class EditDraftDaoTest {
    private val db = Room.inMemoryDatabaseBuilder<PureDatabase>().setDriver(BundledSQLiteDriver()).build()
    private val dao = db.editDraftDao()

    @AfterTest
    fun close() {
        db.close()
    }

    @Test
    fun aDraftNotesItsCopyAndForgetsIt() = runBlocking {
        for (id in 1L..3L) dao.put(draft(id))
        dao.noteCopy(1, "copy1")
        dao.noteCopy(2, "copy2")
        assertEquals("copy1", dao.find(1)?.copyUri)
        assertEquals(listOf("copy2"), dao.copiesOfAllExcept(listOf(1)))
        dao.noteCopy(2, null)
        assertEquals(emptyList(), dao.copiesOfAllExcept(listOf(1)))
    }

    @Test
    fun aDraftIsStoredFoundChangedAndReplaced() = runBlocking {
        assertNull(dao.find(1))
        dao.put(draft(1))
        assertEquals(draft(1), dao.find(1))
        dao.change(1, "changed")
        assertEquals(draft(1).copy(operation = "changed"), dao.find(1))
        dao.put(draft(1))
        assertEquals(draft(1), dao.find(1))
    }

    @Test
    fun changingADraftThatIsGoneDoesNotBringItBack() = runBlocking {
        dao.change(1, "changed")
        assertNull(dao.find(1))
    }

    @Test
    fun deleteAllExceptKeepsTheNamedOnes() = runBlocking {
        for (id in 1L..3L) dao.put(draft(id))
        dao.deleteAllExcept(listOf(2))
        assertEquals(listOf(null, draft(2), null), (1L..3L).map { dao.find(it) })
        dao.deleteAllExcept(emptyList())
        assertNull(dao.find(2))
    }

    @Test
    fun aNewSnapshotOfTheGalleryLeavesDraftsAlone() = runBlocking {
        dao.put(draft(1))
        db.mediaDao().replaceSnapshot(emptyList())
        assertEquals(draft(1), dao.find(1))
    }

    private fun draft(id: Long) = EditDraftRow(id, "content://media/external/images/media/$id", 400, 300, "crop")
}
