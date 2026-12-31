package purenav.app.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.flow.Flow
import purenav.core.data.LanguageSetting
import purenav.core.model.Language

class StoredLanguage(settings: DataStore<Preferences>) : LanguageSetting {
    private val choice = StoredChoice(settings, "language", Language.entries)

    override val toApply: Flow<Language?> = choice.current

    override suspend fun choose(language: Language) = choice.choose(language)
}
