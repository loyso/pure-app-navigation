package purenav.core.testing

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import purenav.core.db.ShownVersionDao
import purenav.core.db.ShownVersionRow

class FakeShownVersionDao : ShownVersionDao {
    var failure: Exception? = null
    private val edits = MutableStateFlow(emptyMap<Long, Int>())

    override fun observeAll(): Flow<List<ShownVersionRow>> = edits.map { all -> all.map { (photo, edit) -> ShownVersionRow(photo, edit) } }

    override suspend fun put(version: ShownVersionRow) = change { it + (version.photoId to version.edit) }

    override suspend fun delete(photoId: Long) = change { it - photoId }

    private fun change(work: (Map<Long, Int>) -> Map<Long, Int>) {
        failure?.let { throw it }
        edits.update(work)
    }
}
