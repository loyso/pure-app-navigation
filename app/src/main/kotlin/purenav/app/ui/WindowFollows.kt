package purenav.app.ui

import android.app.UiModeManager
import android.content.Context
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import purenav.core.model.ThemeChoice

@Composable
fun WindowFollows(theme: ThemeChoice) {
    val activity = LocalActivity.current as? ComponentActivity ?: return
    val isDark = theme.isDark()
    val background = MaterialTheme.colorScheme.background.toArgb()
    LaunchedEffect(activity, isDark) {
        activity.enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.Transparent.toArgb(), Color.Transparent.toArgb()) { isDark },
            navigationBarStyle = SystemBarStyle.auto(background, background) { isDark },
        )
    }
    LaunchedEffect(activity, theme) { activity.startsNextTimeIn(theme) }
}

private fun Context.startsNextTimeIn(theme: ThemeChoice) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    getSystemService(UiModeManager::class.java).setApplicationNightMode(
        when (theme) {
            ThemeChoice.System -> UiModeManager.MODE_NIGHT_AUTO
            ThemeChoice.Light -> UiModeManager.MODE_NIGHT_NO
            ThemeChoice.Dark -> UiModeManager.MODE_NIGHT_YES
        },
    )
}
