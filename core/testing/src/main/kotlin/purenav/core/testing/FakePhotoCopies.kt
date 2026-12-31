package purenav.core.testing

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import purenav.core.data.ConsentRequest
import purenav.core.data.CopyPlace
import purenav.core.data.PhotoCopies
import purenav.core.model.EditOperation

class FakePhotoCopies(
    private val onDeleted: (id: Long) -> Unit = {},
    private val onPublished: (id: Long, place: CopyPlace) -> Unit = { _, _ -> },
) : PhotoCopies {
    data class Copy(val place: CopyPlace, val operation: EditOperation? = null, val isPublished: Boolean = false)

    val all = ConcurrentHashMap<String, Copy>()
    var canCreate = true
    var canWrite = true
    var refusal: ConsentRequest? = null
    var beforeWriting: suspend () -> Unit = {}
    var beforePublishing: suspend () -> Unit = {}

    override suspend fun create(place: CopyPlace): String? {
        if (!canCreate) return null
        val address = "content://media/external_primary/images/media/${FIRST_ID + all.size}"
        all[address] = Copy(place)
        return address
    }

    override suspend fun write(copy: String, source: String, operation: EditOperation): Boolean {
        beforeWriting()
        return canWrite && all.computeIfPresent(copy) { _, it -> it.copy(operation = operation) } != null
    }

    override suspend fun publish(copy: String): Boolean {
        beforePublishing()
        val published = all.computeIfPresent(copy) { _, it -> it.copy(isPublished = true) } ?: return false
        onPublished(copy.substringAfterLast('/').toLong(), published.place)
        return true
    }

    override suspend fun isPublished(copy: String): Boolean = all[copy]?.isPublished == true

    override suspend fun discardUnpublished(copy: String) {
        if (!isPublished(copy)) all.remove(copy)
    }

    val deleted = CopyOnWriteArrayList<String>()

    override suspend fun delete(photos: List<String>): ConsentRequest? {
        refusal?.let { return it }
        photos.filter { it !in deleted }.forEach { photo ->
            deleted += photo
            onDeleted(photo.substringAfterLast('/').toLong())
        }
        return null
    }

    private companion object {
        const val FIRST_ID = 100L
    }
}
