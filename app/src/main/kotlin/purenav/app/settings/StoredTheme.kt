package purenav.app.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import purenav.core.data.ThemeSetting
import purenav.core.model.ThemeChoice

class StoredTheme(settings: DataStore<Preferences>) : ThemeSetting {
    private val choice = StoredChoice(settings, "theme", ThemeChoice.entries)

    override val theme: Flow<ThemeChoice> = choice.current.map { it ?: ThemeChoice.System }

    override suspend fun choose(theme: ThemeChoice) = choice.choose(theme)
}
