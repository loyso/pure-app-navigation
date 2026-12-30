package purenav.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import purenav.core.nav.Route
import purenav.core.nav.parseRoute

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val links = Channel<String>(Channel.UNLIMITED)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val startRoutes = intent?.dataString?.let { parseRoute(it, testLinks = BuildConfig.DEBUG) } ?: listOf(Route.Grid)
        setContent { App(startRoutes, links.receiveAsFlow(), testLinks = BuildConfig.DEBUG) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.dataString?.let { links.trySend(it) }
    }
}
