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

class StoredChoice<T : Enum<T>>(
    private val settings: DataStore<Preferences>,
    name: String,
    private val choices: List<T>,
    private val default: T,
) {
    private val key = stringPreferencesKey(name)
    private val chosen = MutableStateFlow<T?>(null)

    private val stored = settings.data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }

    val current: Flow<T> = combine(chosen, stored) { chosen, stored -> chosen ?: stored.choice() }.distinctUntilChanged()

    suspend fun choose(choice: T) {
        chosen.value = choice
        try {
            settings.edit { it[key] = choice.name }
        } catch (_: IOException) {
        }
    }

    private fun Preferences.choice() = choices.find { it.name == this[key] } ?: default
}
