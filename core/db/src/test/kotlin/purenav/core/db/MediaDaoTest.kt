package purenav.core.db

import androidx.room3.Room
import androidx.room3.useWriterConnection
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.SQLiteException
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield

class MediaDaoTest {
    private val db = Room.inMemoryDatabaseBuilder<PureDatabase>().setDriver(BundledSQLiteDriver()).build()
    private val dao = db.mediaDao()

    @AfterTest
    fun close() {
        db.close()
    }

    @Test
    fun observeAllOrdersNewestFirstThenByIdDescending() = runBlocking {
        dao.replaceSnapshot(listOf(row(1, takenAt = 100), row(2, takenAt = 300), row(3, takenAt = 300)))
        assertEquals(listOf(3L, 2L, 1L), dao.observeAll().first().map { it.id })
    }

    @Test
    fun observeFindsOneRowAndNullForMissing() = runBlocking {
        dao.replaceSnapshot(listOf(row(7)))
        assertEquals(7L, dao.observe(7).first()?.id)
        assertNull(dao.observe(8).first())
    }

    @Test
    fun observeNamedFindsEveryNameWithTheSameBeginning() = runBlocking {
        val names = listOf("IMG_1.jpg", "IMG_1_edit1.jpg", "IMG_10.jpg", "img_1.jpg", "PIC_1.jpg", "IMG%1.jpg")
        dao.replaceSnapshot(names.mapIndexed { index, name -> row(index.toLong()).copy(displayName = name) })
        assertEquals(setOf("IMG_1.jpg", "IMG_1_edit1.jpg", "IMG_10.jpg"), dao.observeNamed("IMG_1").first().map { it.displayName }.toSet())
    }

    @Test
    fun replaceSnapshotDeletesRowsMissingFromTheNewSnapshot() = runBlocking {
        dao.replaceSnapshot(listOf(row(1), row(2), row(3)))
        dao.replaceSnapshot(listOf(row(2), row(4)))
        assertEquals(setOf(2L, 4L), dao.observeAll().first().map { it.id }.toSet())
    }

    @Test
    fun aSnapshotThatDoesNotFitFailsAndTheOldOneStays() = runBlocking {
        val small = Room.inMemoryDatabaseBuilder<PureDatabase>().setDriver(SmallDatabase).build()
        val dao = small.mediaDao()
        dao.replaceSnapshot(listOf(row(1)))
        assertFailsWith<SQLiteException> { dao.replaceSnapshot((1L..5_000L).map { row(it) }) }
        assertEquals(listOf(1L), dao.observeAll().first().map { it.id })
        dao.replaceSnapshot(listOf(row(2)))
        assertEquals(listOf(2L), dao.observeAll().first().map { it.id })
        small.close()
    }

    @Test
    fun replaceSnapshotWritesOnlyWhatIsDifferent() = runBlocking {
        val old = listOf(row(1), row(2), row(3))
        dao.replaceSnapshot(old)
        assertEquals(0, rowsWrittenBy { dao.replaceSnapshot(old.reversed()) })
        val new = listOf(row(1), row(2).copy(width = 200), row(4))
        assertEquals(3, rowsWrittenBy { dao.replaceSnapshot(new) })
        assertEquals(new.toSet(), dao.all().toSet())
    }

    @Test
    fun theSameSnapshotAgainIsNoNewsForObservers() = runBlocking {
        dao.replaceSnapshot(listOf(row(1)))
        val seen = async(start = CoroutineStart.UNDISPATCHED) { dao.observeAll().take(2).toList() }
        yield()
        repeat(5) { dao.replaceSnapshot(listOf(row(1))) }
        dao.replaceSnapshot(listOf(row(2)))
        assertEquals(listOf(listOf(row(1)), listOf(row(2))), seen.await())
    }

    @Test
    fun replaceSnapshotHandlesMoreRowsThanSqliteVariableLimit() = runBlocking {
        dao.replaceSnapshot((1L..5_000L).map { row(it) })
        dao.replaceSnapshot((2_501L..5_000L).map { row(it) })
        assertEquals(2_500, dao.observeAll().first().size)
    }

    @Test
    fun observersNeverSeeAHalfAppliedSnapshot() = runBlocking {
        val old = (1L..100L).map { row(it) }
        val new = (101L..200L).map { row(it) }
        dao.replaceSnapshot(old)
        val seen = async(start = CoroutineStart.UNDISPATCHED) {
            dao.observeAll().takeWhile { snapshot -> snapshot.map { it.id }.toSet() != new.map { it.id }.toSet() }.toList()
        }
        yield()
        dao.replaceSnapshot(new)
        val oldIds = old.map { it.id }.toSet()
        assertTrue(seen.await().all { snapshot -> snapshot.map { it.id }.toSet() == oldIds })
    }

    private suspend fun rowsWrittenBy(work: suspend () -> Unit): Int {
        val before = rowsWritten()
        work()
        return rowsWritten() - before
    }

    private suspend fun rowsWritten(): Int = db.useWriterConnection { connection ->
        connection.usePrepared("SELECT total_changes()") { it.step(); it.getInt(0) }
    }

    private fun row(id: Long, takenAt: Long = 0) = MediaRow(
        id = id,
        contentUri = "content://media/external/images/media/$id",
        width = 100,
        height = 100,
        orientation = 0,
        dateTakenMs = takenAt,
        mimeType = "image/jpeg",
        volume = null,
    )

    private object SmallDatabase : SQLiteDriver {
        override fun open(fileName: String): SQLiteConnection =
            BundledSQLiteDriver().open(fileName).apply { execSQL("PRAGMA max_page_count = 20") }
    }
}
