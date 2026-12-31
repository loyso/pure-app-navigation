package purenav.app.ui

import android.app.Activity
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import purenav.app.R
import purenav.core.model.Language

@Composable
fun languageInUse(): Language {
    val tag = stringResource(R.string.language_tag)
    return Language.entries.find { it.tag == tag } ?: Language.English
}

fun Activity.speak(language: Language?) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return
    val spoken = Configuration(resources.configuration)
    spoken.setLocales(language?.let { LocaleList.forLanguageTags(it.tag) } ?: Resources.getSystem().configuration.locales)
    @Suppress("DEPRECATION")
    resources.updateConfiguration(spoken, resources.displayMetrics)
    window.decorView.dispatchConfigurationChanged(spoken)
}
