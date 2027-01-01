package purenav.core.data

import kotlinx.coroutines.flow.Flow
import purenav.core.model.Language
import purenav.core.model.ThemeChoice
import purenav.core.model.ThumbnailSize

data class Settings(
    val size: ThumbnailSize = ThumbnailSize.Small,
    val theme: ThemeChoice = ThemeChoice.System,
    val language: Language? = null,
    val sound: Boolean = false,
    val autoplay: Boolean = true,
)

interface SettingsStore {
    val settings: Flow<Settings>

    suspend fun change(edit: (Settings) -> Settings)
}
