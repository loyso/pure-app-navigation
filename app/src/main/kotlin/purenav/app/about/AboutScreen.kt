package purenav.app.about

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import purenav.app.BuildConfig

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val browser = LocalUriHandler.current
    AboutContent(BuildConfig.VERSION_NAME, libraries, onBack, onOpenLicense = { browser.openIfPossible(it.url) })
}

private fun UriHandler.openIfPossible(url: String) {
    try {
        openUri(url)
    } catch (_: IllegalArgumentException) {
    }
}
