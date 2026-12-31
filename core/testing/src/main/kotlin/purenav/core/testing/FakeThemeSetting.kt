package purenav.core.testing

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import purenav.core.data.ThemeSetting
import purenav.core.model.ThemeChoice

class FakeThemeSetting(initial: ThemeChoice? = ThemeChoice.System) : ThemeSetting {
    private val current = MutableStateFlow(initial)

    override val theme: Flow<ThemeChoice> = current.filterNotNull()

    override suspend fun choose(theme: ThemeChoice) {
        current.value = theme
    }
}
