package purenav.core.db

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class ShownVersionDaoTest {
    private val db = Room.inMemoryDatabaseBuilder<PureDatabase>().setDriver(BundledSQLiteDriver()).build()
    private val dao = db.shownVersionDao()

    @AfterTest
    fun close() {
        db.close()
    }

    @Test
    fun aPhotoHasOneShownVersionThatCanBeForgotten() = runBlocking {
        dao.put(ShownVersionRow(1, edit = 2))
        dao.put(ShownVersionRow(1, edit = 0))
        dao.put(ShownVersionRow(3, edit = 1))
        assertEquals(setOf(ShownVersionRow(1, 0), ShownVersionRow(3, 1)), dao.observeAll().first().toSet())
        dao.delete(1)
        assertEquals(listOf(ShownVersionRow(3, 1)), dao.observeAll().first())
    }
}
