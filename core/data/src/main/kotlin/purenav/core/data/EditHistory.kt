package purenav.core.data

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import purenav.core.db.ShownVersionDao
import purenav.core.db.ShownVersionRow
import purenav.core.model.MediaId

class EditHistory(
    private val shownVersions: ShownVersionDao,
    private val repository: MediaRepository,
    private val isDatabaseError: (Throwable) -> Boolean,
) {
    private val oneStepAtATime = Mutex()

    suspend fun undo(photo: MediaId) = step(photo, -1)

    suspend fun redo(photo: MediaId) = step(photo, +1)

    suspend fun showNewest(photo: MediaId) = change { shownVersions.delete(photo.value) }

    private suspend fun step(photo: MediaId, by: Int) = oneStepAtATime.withLock {
        val stack = repository.stackOf(photo) ?: return@withLock
        val version = stack.version + by
        when {
            version !in 0..stack.edits.size -> Unit
            version == stack.edits.size -> showNewest(photo)
            else -> change { shownVersions.put(ShownVersionRow(photo.value, stack.editAt(version))) }
        }
    }

    private suspend fun change(work: suspend () -> Unit) {
        try {
            work()
        } catch (error: Exception) {
            if (!isDatabaseError(error)) throw error
        }
    }
}
