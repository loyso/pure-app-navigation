package purenav.core.testing

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import purenav.core.db.MediaDao
import purenav.core.db.MediaRow

class FakeMediaDao(initial: List<MediaRow> = emptyList()) : MediaDao {
    private val rows = MutableStateFlow(initial)

    var storeFailure: Exception? = null

    var readFailure: Exception? = null

    var replaceCount = 0
        private set

    override fun observeAll(): Flow<List<MediaRow>> =
        rows.map { it.sortedWith(compareByDescending<MediaRow> { row -> row.dateTakenMs }.thenByDescending { row -> row.id }) }
            .failingWhenAsked()

    override fun observe(id: Long): Flow<MediaRow?> = rows.map { it.find { row -> row.id == id } }.failingWhenAsked()

    override fun observeNamed(beginning: String): Flow<List<MediaRow>> =
        rows.map { all -> all.filter { it.displayName.startsWith(beginning) } }.failingWhenAsked()

    override suspend fun replaceSnapshot(rows: List<MediaRow>) {
        storeFailure?.let { throw it }
        replaceCount++
        val generation = (maxGeneration() ?: 0L) + 1
        this.rows.value = rows.map { it.copy(generation = generation) }
    }

    override suspend fun upsertAll(rows: List<MediaRow>) {
        this.rows.update { current -> (current.associateBy { it.id } + rows.associateBy { it.id }).values.toList() }
    }

    override suspend fun maxGeneration(): Long? = rows.value.maxOfOrNull { it.generation }

    override suspend fun deleteOlderThan(generation: Long) {
        rows.update { current -> current.filter { it.generation >= generation } }
    }

    private fun <T> Flow<T>.failingWhenAsked(): Flow<T> = onStart { readFailure?.let { throw it } }
}
