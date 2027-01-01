package purenav.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.expressiveLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import purenav.core.model.ThemeChoice

val LocalIsDark = staticCompositionLocalOf { false }

@Composable
fun PureTheme(theme: ThemeChoice = ThemeChoice.System, content: @Composable () -> Unit) {
    val isDark = theme.isDark()
    CompositionLocalProvider(LocalIsDark provides isDark) {
        MaterialExpressiveTheme(colorScheme = if (isDark) darkColorScheme() else expressiveLightColorScheme()) {
            Surface(color = MaterialTheme.colorScheme.background, content = content)
        }
    }
}

@Composable
fun ThemeChoice.isDark(): Boolean = when (this) {
    ThemeChoice.System -> isSystemInDarkTheme()
    ThemeChoice.Light -> false
    ThemeChoice.Dark -> true
}
