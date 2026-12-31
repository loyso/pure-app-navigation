package purenav.core.data

import purenav.core.model.EditOperation

interface PhotoCopies {
    suspend fun create(place: CopyPlace): String?
    suspend fun write(copy: String, source: String, operation: EditOperation): Boolean
    suspend fun publish(copy: String): Boolean
    suspend fun isPublished(copy: String): Boolean
    suspend fun discardUnpublished(copy: String)
    suspend fun delete(photos: List<String>): ConsentRequest?
}

interface ConsentRequest

data class CopyPlace(val volume: String?, val folder: String, val name: String)
