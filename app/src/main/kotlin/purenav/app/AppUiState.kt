package purenav.app

import purenav.core.model.Language
import purenav.core.model.ThemeChoice

data class AppUiState(val theme: ThemeChoice, val languageToApply: Language?)
