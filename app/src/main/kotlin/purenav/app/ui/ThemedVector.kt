package purenav.app.ui

import android.content.res.Configuration
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.vectorResource

@Composable
fun themedVector(@DrawableRes id: Int): ImageVector {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isDark = LocalIsDark.current
    return remember(context, configuration, isDark, id) {
        val themed = Configuration(configuration).apply {
            uiMode = uiMode and Configuration.UI_MODE_NIGHT_MASK.inv() or
                if (isDark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
        }
        ImageVector.vectorResource(res = context.createConfigurationContext(themed).resources, resId = id)
    }
}
