package purenav.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import purenav.app.state.WhileOnScreen
import purenav.core.data.Settings
import purenav.core.data.SettingsStore

@HiltViewModel
class AppViewModel @Inject constructor(store: SettingsStore) : ViewModel() {
    val settings: StateFlow<Settings?> = store.settings.stateIn(viewModelScope, WhileOnScreen, null)
}
