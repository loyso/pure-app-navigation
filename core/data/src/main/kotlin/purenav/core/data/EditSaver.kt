package purenav.core.data

class EditSaver(
    private val continuations: ContinuationStore,
    private val copies: PhotoCopies,
    private val repository: MediaRepository,
    private val history: EditHistory,
) {
    suspend fun save(draft: EditDraft, askUser: suspend (ConsentRequest) -> Boolean): Boolean {
        val copy = repository.stackOf(draft.photo)?.placeOfNextEdit()?.let { copies.create(it) } ?: return false
        continuations.noteCopy(draft.photo, copy)
        if (!copies.write(copy, draft.contentUri, draft.operation) || !copies.publish(copy)) {
            startOver(draft, copy)
            return false
        }
        finish(draft, copy, askUser)
        return true
    }

    suspend fun wasSavedBefore(draft: EditDraft, askUser: suspend (ConsentRequest) -> Boolean): Boolean {
        val copy = draft.copy ?: return false
        if (copies.isPublished(copy)) {
            finish(draft, copy, askUser)
            return true
        }
        startOver(draft, copy)
        return false
    }

    private suspend fun finish(draft: EditDraft, copy: String, askUser: suspend (ConsentRequest) -> Boolean) {
        repository.ensureStored(copy)
        history.showNewest(draft.photo)
        val undone = repository.stackOf(draft.photo)?.undoneSince(draft.contentUri).orEmpty()
        delete(undone.filter { it.id != idOf(copy) }.map { it.contentUri }, askUser)
    }

    private suspend fun delete(photos: List<String>, askUser: suspend (ConsentRequest) -> Boolean) {
        if (photos.isEmpty()) return
        var request = copies.delete(photos)
        repeat(photos.size) {
            if (!askUser(request ?: return)) return
            request = copies.delete(photos)
        }
    }

    private suspend fun startOver(draft: EditDraft, copy: String) {
        copies.discardUnpublished(copy)
        continuations.noteCopy(draft.photo, copy = null)
    }
}
