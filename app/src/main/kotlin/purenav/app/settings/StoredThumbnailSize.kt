package purenav.app.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.flow.Flow
import purenav.core.data.ThumbnailSizeSetting
import purenav.core.model.ThumbnailSize

class StoredThumbnailSize(settings: DataStore<Preferences>) : ThumbnailSizeSetting {
    private val choice = StoredChoice(settings, "thumbnail_size", ThumbnailSize.entries, default = ThumbnailSize.Small)

    override val size: Flow<ThumbnailSize> = choice.current

    override suspend fun choose(size: ThumbnailSize) = choice.choose(size)
}
