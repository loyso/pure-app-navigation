package purenav.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import purenav.app.state.WhileOnScreen
import purenav.core.data.LanguageSetting
import purenav.core.data.ThemeSetting
import purenav.core.model.Language
import purenav.core.model.ThemeChoice

@HiltViewModel
class AppViewModel @Inject constructor(private val theme: ThemeSetting, private val language: LanguageSetting) : ViewModel() {
    val state: StateFlow<AppUiState?> = combine(theme.theme, language.toApply, ::AppUiState).stateIn(viewModelScope, WhileOnScreen, null)

    fun onChooseTheme(choice: ThemeChoice) {
        viewModelScope.launch { theme.choose(choice) }
    }

    fun onChooseLanguage(choice: Language) {
        viewModelScope.launch { language.choose(choice) }
    }
}
