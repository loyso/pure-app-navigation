package purenav.core.data

import kotlinx.coroutines.flow.Flow
import purenav.core.model.ThumbnailSize

interface ThumbnailSizeSetting {
    val size: Flow<ThumbnailSize>

    suspend fun choose(size: ThumbnailSize)
}
