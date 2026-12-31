package purenav.app.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.flow.Flow
import purenav.core.data.ThemeSetting
import purenav.core.model.ThemeChoice

class StoredTheme(settings: DataStore<Preferences>) : ThemeSetting {
    private val choice = StoredChoice(settings, "theme", ThemeChoice.entries, default = ThemeChoice.System)

    override val theme: Flow<ThemeChoice> = choice.current

    override suspend fun choose(theme: ThemeChoice) = choice.choose(theme)
}
