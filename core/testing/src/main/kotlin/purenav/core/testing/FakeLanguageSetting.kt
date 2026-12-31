package purenav.core.testing

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import purenav.core.data.LanguageSetting
import purenav.core.model.Language

class FakeLanguageSetting : LanguageSetting {
    private val current = MutableStateFlow<Language?>(null)

    override val toApply: Flow<Language?> = current

    override suspend fun choose(language: Language) {
        current.value = language
    }
}
