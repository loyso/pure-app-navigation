package purenav.core.testing

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import purenav.core.db.MediaRow

class FakeMediaDaoTest {
    @Test
    fun observeAllOrdersNewestFirstThenByIdDescending() = runTest {
        val dao = FakeMediaDao(listOf(row(1, takenAt = 100), row(2, takenAt = 300), row(3, takenAt = 300)))
        assertEquals(listOf(3L, 2L, 1L), dao.observeAll().first().map { it.id })
    }

    @Test
    fun observeFindsOneRowAndNullForMissing() = runTest {
        val dao = FakeMediaDao(listOf(row(7)))
        assertEquals(7L, dao.observe(7).first()?.id)
        assertNull(dao.observe(8).first())
    }

    @Test
    fun replaceSnapshotKeepsOnlyTheNewRowsAndCountsCalls() = runTest {
        val dao = FakeMediaDao(listOf(row(1), row(2)))
        dao.replaceSnapshot(listOf(row(2), row(3)))
        assertEquals(setOf(2L, 3L), dao.observeAll().first().map { it.id }.toSet())
        assertEquals(1, dao.replaceCount)
    }

    @Test
    fun observeNamedFindsEveryNameWithTheSameBeginning() = runTest {
        val dao = FakeMediaDao(listOf(row(1).copy(displayName = "IMG_1.jpg"), row(2).copy(displayName = "IMG_1_edit1.jpg"), row(3).copy(displayName = "PIC_1.jpg")))
        assertEquals(listOf(1L, 2L), dao.observeNamed("IMG_1").first().map { it.id })
    }

    @Test
    fun failsWhenAskedAndKeepsItsRows() = runTest {
        val dao = FakeMediaDao(listOf(row(1)))
        dao.storeFailure = IllegalStateException()
        dao.readFailure = IllegalStateException()
        assertFailsWith<IllegalStateException> { dao.replaceSnapshot(listOf(row(2))) }
        assertFailsWith<IllegalStateException> { dao.observeAll().first() }
        assertFailsWith<IllegalStateException> { dao.observe(1).first() }
        dao.readFailure = null
        assertEquals(listOf(1L), dao.observeAll().first().map { it.id })
        assertEquals(0, dao.replaceCount)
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
}
