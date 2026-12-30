package purenav.core.testing

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import purenav.core.data.ThumbnailSizeSetting
import purenav.core.model.ThumbnailSize

class FakeThumbnailSizeSetting(initial: ThumbnailSize? = ThumbnailSize.Small) : ThumbnailSizeSetting {
    private val current = MutableStateFlow(initial)

    override val size: Flow<ThumbnailSize> = current.filterNotNull()

    override suspend fun choose(size: ThumbnailSize) {
        current.value = size
    }
}
