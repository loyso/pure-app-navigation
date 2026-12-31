package purenav.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import purenav.app.state.WhileOnScreen
import purenav.core.data.ThemeSetting
import purenav.core.model.ThemeChoice

@HiltViewModel
class AppViewModel @Inject constructor(private val setting: ThemeSetting) : ViewModel() {
    val theme: StateFlow<ThemeChoice?> = setting.theme.stateIn(viewModelScope, WhileOnScreen, null)

    fun onChooseTheme(theme: ThemeChoice) {
        viewModelScope.launch { setting.choose(theme) }
    }
}
