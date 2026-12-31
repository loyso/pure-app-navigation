package purenav.core.nav

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import purenav.core.model.MediaId

@Serializable
sealed interface Route : NavKey {
    @Serializable
    data object Grid : Route

    @Serializable
    data object About : Route

    @Serializable
    data class Viewer(val mediaId: MediaId) : Route

    @Serializable
    data class Editor(val mediaId: MediaId) : Route
}
