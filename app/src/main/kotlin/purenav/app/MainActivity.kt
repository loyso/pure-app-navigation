package purenav.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import purenav.core.data.ContinuationStore
import purenav.core.nav.Route
import purenav.core.nav.parseRoute

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var continuations: ContinuationStore

    private val links = Channel<String>(Channel.UNLIMITED)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val startRoutes = intent?.dataString?.let { parseRoute(it, testLinks = BuildConfig.DEBUG) } ?: listOf(Route.Grid)
        setContent { App(startRoutes, links.receiveAsFlow(), testLinks = BuildConfig.DEBUG, onRoutes = ::keepDraftsOnTheBackStack) }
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
