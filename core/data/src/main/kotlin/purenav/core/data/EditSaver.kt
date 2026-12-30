package purenav.core.data

class EditSaver(
    private val continuations: ContinuationStore,
    private val copies: PhotoCopies,
    private val repository: MediaRepository,
    private val history: EditHistory,
) {
    suspend fun save(draft: EditDraft): Boolean {
        val copy = repository.stackOf(draft.photo)?.placeOfNextEdit()?.let { copies.create(it) } ?: return false
        continuations.noteCopy(draft.photo, copy)
        if (!copies.write(copy, draft.contentUri, draft.operation) || !copies.publish(copy)) {
            startOver(draft, copy)
            return false
        }
        finish(draft, copy)
        return true
    }

    suspend fun wasSavedBefore(draft: EditDraft): Boolean {
        val copy = draft.copy ?: return false
        if (copies.isPublished(copy)) {
            finish(draft, copy)
            return true
        }
        startOver(draft, copy)
        return false
    }

    private suspend fun finish(draft: EditDraft, copy: String) {
        repository.awaitStored(copy)
        history.showNewest(draft.photo)
        val undone = repository.stackOf(draft.photo)?.undoneSince(draft.contentUri).orEmpty()
        undone.filter { it.id != idOf(copy) }.forEach { copies.deleteOwn(it.contentUri) }
    }

    private suspend fun startOver(draft: EditDraft, copy: String) {
        copies.discardUnpublished(copy)
        continuations.noteCopy(draft.photo, copy = null)
    }
}
