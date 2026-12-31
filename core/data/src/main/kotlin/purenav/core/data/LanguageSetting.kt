package purenav.core.data

import kotlinx.coroutines.flow.Flow
import purenav.core.model.Language

interface LanguageSetting {
    val toApply: Flow<Language?>

    suspend fun choose(language: Language)
}
