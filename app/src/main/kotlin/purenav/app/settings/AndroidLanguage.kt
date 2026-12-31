package purenav.app.settings

import android.app.LocaleManager
import android.os.Build
import android.os.LocaleList
import androidx.annotation.RequiresApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import purenav.core.data.Settings
import purenav.core.data.SettingsStore

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
class AndroidLanguage(private val stored: SettingsStore, private val android: LocaleManager) : SettingsStore {
    override val settings: Flow<Settings> = stored.settings.map { it.copy(language = null) }

    override suspend fun change(edit: (Settings) -> Settings) {
        edit(settings.first()).language?.let { android.applicationLocales = LocaleList.forLanguageTags(it.tag) }
        stored.change { edit(it).copy(language = null) }
    }
}
