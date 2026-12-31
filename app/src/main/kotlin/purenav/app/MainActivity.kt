package purenav.app

import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import purenav.app.ui.speak
import purenav.core.data.ContinuationStore
import purenav.core.nav.Route
import purenav.core.nav.parseRoute

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var continuations: ContinuationStore

    private val app: AppViewModel by viewModels()
    private var shown by mutableStateOf<AppUiState?>(null)
    private val links = Channel<String>(Channel.UNLIMITED)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val startRoutes = intent?.dataString?.let { parseRoute(it, testLinks = BuildConfig.DEBUG) } ?: listOf(Route.Grid)
        lifecycleScope.launch {
            app.state.filterNotNull().collect {
                if (it.languageToApply != shown?.languageToApply) speak(it.languageToApply)
                shown = it
            }
        }
        setContent {
            shown?.let {
                App(it.theme, app::onChooseTheme, app::onChooseLanguage, startRoutes, links.receiveAsFlow(), testLinks = BuildConfig.DEBUG, onRoutes = ::keepDraftsOnTheBackStack)
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        speak(shown?.languageToApply)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.dataString?.let { links.trySend(it) }
    }

    private suspend fun keepDraftsOnTheBackStack(routes: List<Route>) {
        continuations.keepOnly(routes.filterIsInstance<Route.Editor>().map { it.mediaId })
    }
}
