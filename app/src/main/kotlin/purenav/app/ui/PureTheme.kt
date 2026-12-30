package purenav.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.expressiveLightColorScheme
import androidx.compose.runtime.Composable

@Composable
fun PureTheme(content: @Composable () -> Unit) {
    MaterialExpressiveTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else expressiveLightColorScheme()) {
        Surface(color = MaterialTheme.colorScheme.background, content = content)
    }
}
