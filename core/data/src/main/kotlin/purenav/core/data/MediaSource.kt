package purenav.core.data

import kotlinx.coroutines.flow.Flow

interface MediaSource {
    fun observe(): Flow<GalleryRead>

    fun refresh()
}
