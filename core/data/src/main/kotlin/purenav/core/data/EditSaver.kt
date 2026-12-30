package purenav.core.data

class EditSaver(
    private val continuations: ContinuationStore,
    private val copies: PhotoCopies,
    private val repository: MediaRepository,
) {
    suspend fun save(draft: EditDraft): Boolean {
        val copy = repository.placeOfNextEdit(draft.photo)?.let { copies.create(it) } ?: return false
        continuations.noteCopy(draft.photo, copy)
        if (!copies.write(copy, draft.contentUri, draft.operation) || !copies.publish(copy)) {
            startOver(draft, copy)
            return false
        }
        repository.awaitStored(copy)
        return true
    }

    suspend fun wasSavedBefore(draft: EditDraft): Boolean {
        val copy = draft.copy ?: return false
        if (copies.isPublished(copy)) return true
        startOver(draft, copy)
        return false
    }

    private suspend fun startOver(draft: EditDraft, copy: String) {
        copies.discardUnpublished(copy)
        continuations.noteCopy(draft.photo, copy = null)
    }
}
