package purenav.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.expressiveLightColorScheme
import androidx.compose.runtime.Composable
import purenav.core.model.ThemeChoice

@Composable
fun PureTheme(theme: ThemeChoice = ThemeChoice.System, content: @Composable () -> Unit) {
    MaterialExpressiveTheme(colorScheme = if (theme.isDark()) darkColorScheme() else expressiveLightColorScheme()) {
        Surface(color = MaterialTheme.colorScheme.background, content = content)
    }
}

@Composable
fun ThemeChoice.isDark(): Boolean = when (this) {
    ThemeChoice.System -> isSystemInDarkTheme()
    ThemeChoice.Light -> false
    ThemeChoice.Dark -> true
}
