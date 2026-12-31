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
        db.mediaDao().replaceSnapshot(listOf(version(1, 0), version(2, 1), version(3, 2)))
        dao.put(ShownVersionRow(1, edit = 1))
        assertEquals(1, shownVersion())
        dao.put(ShownVersionRow(1, edit = 0))
        assertEquals(0, shownVersion())
        dao.delete(1)
        assertEquals(2, shownVersion())
    }

    private suspend fun shownVersion() = db.mediaDao().observe(1).first()?.version

    private fun version(id: Long, edit: Int) = MediaRow(id, "content://media/external/images/media/$id", 100, 100, 0, 0, "image/jpeg", null, stackId = 1, edit = edit)
}
