package purenav.core.data

import kotlinx.coroutines.flow.Flow
import purenav.core.model.ThemeChoice

interface ThemeSetting {
    val theme: Flow<ThemeChoice>

    suspend fun choose(theme: ThemeChoice)
}
