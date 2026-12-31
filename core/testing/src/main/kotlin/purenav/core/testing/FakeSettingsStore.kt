package purenav.core.testing

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update
import purenav.core.data.Settings
import purenav.core.data.SettingsStore

class FakeSettingsStore(initial: Settings? = Settings()) : SettingsStore {
    private val current = MutableStateFlow(initial)

    override val settings: Flow<Settings> = current.filterNotNull()

    override suspend fun change(edit: (Settings) -> Settings) = current.update { edit(it ?: Settings()) }
}
