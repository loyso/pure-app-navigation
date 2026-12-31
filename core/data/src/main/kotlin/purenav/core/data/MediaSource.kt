package purenav.core.data

import kotlinx.coroutines.flow.Flow

interface MediaSource {
    val changes: Flow<Unit>

    suspend fun read(): GalleryRead
}
