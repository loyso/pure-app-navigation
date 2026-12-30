package purenav.app.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import purenav.core.data.ThumbnailSizeSetting
import purenav.core.model.ThumbnailSize

class StoredThumbnailSize(private val settings: DataStore<Preferences>) : ThumbnailSizeSetting {
    private val chosen = MutableStateFlow<ThumbnailSize?>(null)

    private val stored = settings.data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }

    override val size: Flow<ThumbnailSize> =
        combine(chosen, stored) { chosen, stored -> chosen ?: stored.thumbnailSize() }.distinctUntilChanged()

    override suspend fun choose(size: ThumbnailSize) {
        chosen.value = size
        try {
            settings.edit { it[THUMBNAIL_SIZE] = size.name }
        } catch (_: IOException) {
        }
    }

    private fun Preferences.thumbnailSize() =
        ThumbnailSize.entries.find { it.name == this[THUMBNAIL_SIZE] } ?: ThumbnailSize.Small

    private companion object {
        val THUMBNAIL_SIZE = stringPreferencesKey("thumbnail_size")
    }
}
