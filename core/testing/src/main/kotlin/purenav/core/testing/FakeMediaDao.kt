package purenav.core.testing

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import purenav.core.db.MediaDao
import purenav.core.db.MediaRow
import purenav.core.db.ShownVersionDao
import purenav.core.db.StackRow

class FakeMediaDao(initial: List<MediaRow> = emptyList(), private val shownVersions: ShownVersionDao = FakeShownVersionDao()) : MediaDao {
    private val rows = MutableStateFlow(initial)

    var storeFailure: Exception? = null

    var readFailure: Exception? = null

    var replaceCount = 0
        private set

    override fun observeAll(): Flow<List<StackRow>> =
        stacks().map { it.sortedWith(compareByDescending<StackRow> { stack -> stack.dateTakenMs }.thenByDescending { stack -> stack.id }) }
            .failingWhenAsked()

    override fun observe(id: Long): Flow<StackRow?> =
        stacks().map { stacks -> rows.value.find { it.id == id }?.let { photo -> stacks.find { it.id == photo.stackId } } }.failingWhenAsked()

    override suspend fun versionsOf(id: Long): List<MediaRow> {
        readFailure?.let { throw it }
        val photo = rows.value.find { it.id == id } ?: return emptyList()
        return rows.value.versionsIn(photo.stackId)
    }

    override suspend fun replaceSnapshot(rows: List<MediaRow>) {
        storeFailure?.let { throw it }
        replaceCount++
        this.rows.value = rows
    }

    override suspend fun all(): List<MediaRow> = rows.value

    override suspend fun upsertAll(rows: List<MediaRow>) {
        this.rows.update { current -> (current.associateBy { it.id } + rows.associateBy { it.id }).values.toList() }
    }

    override suspend fun deleteAll(rows: List<MediaRow>) {
        this.rows.update { current -> current - rows.toSet() }
    }

    private fun <T> Flow<T>.failingWhenAsked(): Flow<T> = onStart { readFailure?.let { throw it } }

    private fun stacks(): Flow<List<StackRow>> = combine(rows, shownVersions.observeAll()) { photos, shown ->
        val undone = shown.associate { it.photoId to it.edit }
        photos.filter { it.edit == 0 }.map { original ->
            val versions = photos.versionsIn(original.id)
            val visible = versions.filter { it.edit <= (undone[original.id] ?: Int.MAX_VALUE) }
            val top = visible.last()
            StackRow(original.id, top.contentUri, top.width, top.height, top.orientation, original.dateTakenMs, versions.size, visible.size - 1)
        }
    }

    private fun List<MediaRow>.versionsIn(stack: Long) = filter { it.stackId == stack }.sortedWith(compareBy<MediaRow> { it.edit }.thenByDescending { it.id })
}
