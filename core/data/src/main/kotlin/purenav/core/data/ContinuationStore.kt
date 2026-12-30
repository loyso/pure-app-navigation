package purenav.core.data

import kotlinx.serialization.json.Json
import purenav.core.db.EditDraftDao
import purenav.core.db.EditDraftRow
import purenav.core.model.EditOperation
import purenav.core.model.MediaId

class ContinuationStore(
    private val dao: EditDraftDao,
    private val copies: PhotoCopies,
    private val isDatabaseError: (Throwable) -> Boolean,
) {
    suspend fun begin(draft: EditDraft) = unlessDatabaseFails { dao.put(draft.toRow()) }

    suspend fun find(photo: MediaId): EditDraft? = unlessDatabaseFails { dao.find(photo.value)?.toDraft() }

    suspend fun change(photo: MediaId, operation: EditOperation) = unlessDatabaseFails { dao.change(photo.value, operation.toText()) }

    suspend fun noteCopy(photo: MediaId, copy: String?) = unlessDatabaseFails { dao.noteCopy(photo.value, copy) }

    suspend fun keepOnly(photos: List<MediaId>) = unlessDatabaseFails {
        val kept = photos.map { it.value }
        dao.copiesOfAllExcept(kept).forEach { copies.discardUnpublished(it) }
        dao.deleteAllExcept(kept)
    }

    private suspend fun <T> unlessDatabaseFails(work: suspend () -> T): T? = try {
        work()
    } catch (error: Exception) {
        if (isDatabaseError(error)) null else throw error
    }

    private fun EditDraft.toRow() = EditDraftRow(photo.value, contentUri, width, height, operation.toText(), copy)

    private fun EditDraftRow.toDraft() = EditDraft(MediaId(photoId), contentUri, width, height, Json.decodeFromString(EditOperation.serializer(), operation), copyUri)

    private fun EditOperation.toText() = Json.encodeToString(EditOperation.serializer(), this)
}
