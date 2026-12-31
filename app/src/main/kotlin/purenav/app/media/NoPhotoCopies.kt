package purenav.app.media

import purenav.core.data.ConsentRequest
import purenav.core.data.CopyPlace
import purenav.core.data.PhotoCopies
import purenav.core.model.EditOperation

object NoPhotoCopies : PhotoCopies {
    override suspend fun create(place: CopyPlace): String? = null
    override suspend fun write(copy: String, source: String, operation: EditOperation) = false
    override suspend fun publish(copy: String) = false
    override suspend fun isPublished(copy: String) = false
    override suspend fun discardUnpublished(copy: String) = Unit
    override suspend fun delete(photos: List<String>): ConsentRequest? = null
}
