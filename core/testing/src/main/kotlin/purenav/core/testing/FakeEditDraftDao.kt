package purenav.core.testing

import purenav.core.db.EditDraftDao
import purenav.core.db.EditDraftRow

class FakeEditDraftDao : EditDraftDao {
    private val stored = mutableMapOf<Long, EditDraftRow>()

    val rows: List<EditDraftRow> get() = synchronized(stored) { stored.values.toList() }
    var failure: Exception? = null

    override suspend fun put(draft: EditDraftRow) = change { stored[draft.photoId] = draft }

    override suspend fun find(photoId: Long): EditDraftRow? = change { stored[photoId] }

    override suspend fun change(photoId: Long, operation: String) = change {
        stored[photoId]?.let { stored[photoId] = it.copy(operation = operation) }
        Unit
    }

    override suspend fun noteCopy(photoId: Long, copyUri: String?) = change {
        stored[photoId]?.let { stored[photoId] = it.copy(copyUri = copyUri) }
        Unit
    }

    override suspend fun copiesOfAllExcept(photoIds: List<Long>): List<String> = change {
        stored.values.filter { it.photoId !in photoIds }.mapNotNull { it.copyUri }
    }

    override suspend fun deleteAllExcept(photoIds: List<Long>) = change {
        stored.keys.retainAll(photoIds.toSet())
        Unit
    }

    private fun <T> change(block: () -> T): T {
        failure?.let { throw it }
        return synchronized(stored, block)
    }
}
