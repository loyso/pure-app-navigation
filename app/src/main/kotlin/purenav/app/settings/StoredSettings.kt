package purenav.app.settings

import androidx.datastore.core.DataStore
import androidx.datastore.core.IOException
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.updateAndGet
import purenav.core.data.Settings
import purenav.core.data.SettingsStore
import purenav.core.model.Language
import purenav.core.model.ThemeChoice
import purenav.core.model.ThumbnailSize

class StoredSettings(private val store: DataStore<Preferences>) : SettingsStore {
    private val chosen = MutableStateFlow<Settings?>(null)
    private val stored = store.data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }.map { it.toSettings() }

    override val settings: Flow<Settings> = combine(chosen, stored) { chosen, stored -> chosen ?: stored }.distinctUntilChanged()

    override suspend fun change(edit: (Settings) -> Settings) {
        val before = stored.first()
        val next = checkNotNull(chosen.updateAndGet { edit(it ?: before) })
        try {
            store.edit {
                it[SIZE] = next.size.name
                it[THEME] = next.theme.name
                it[SOUND] = next.sound
                it[AUTOPLAY] = next.autoplay
                next.language?.let { language -> it[LANGUAGE] = language.name }
            }
        } catch (_: IOException) {
        }
    }

    private fun Preferences.toSettings() = Settings(
        size = ThumbnailSize.entries.find { it.name == this[SIZE] } ?: ThumbnailSize.Small,
        theme = ThemeChoice.entries.find { it.name == this[THEME] } ?: ThemeChoice.System,
        language = Language.entries.find { it.name == this[LANGUAGE] },
        sound = this[SOUND] ?: false,
        autoplay = this[AUTOPLAY] ?: true,
    )

    private companion object {
        val SIZE = stringPreferencesKey("thumbnail_size")
        val THEME = stringPreferencesKey("theme")
        val LANGUAGE = stringPreferencesKey("language")
        val SOUND = booleanPreferencesKey("sound_everywhere")
        val AUTOPLAY = booleanPreferencesKey("autoplay")
    }
}
