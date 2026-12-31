package purenav.app.settings

import android.app.LocaleManager
import android.os.Build
import android.os.LocaleList
import androidx.annotation.RequiresApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import purenav.core.data.LanguageSetting
import purenav.core.model.Language

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
class AndroidLanguage(private val android: LocaleManager) : LanguageSetting {
    override val toApply: Flow<Language?> = flowOf(null)

    override suspend fun choose(language: Language) {
        android.applicationLocales = LocaleList.forLanguageTags(language.tag)
    }
}
