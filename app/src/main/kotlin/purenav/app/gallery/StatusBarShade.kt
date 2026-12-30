package purenav.app.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import purenav.app.insets.LocalSafeArea

@Composable
fun StatusBarShade() {
    val density = LocalDensity.current
    val height = with(density) { LocalSafeArea.current.getTop(density).toDp() }
    Spacer(Modifier.fillMaxWidth().height(height).background(shade(MaterialTheme.colorScheme.background)))
}

private fun shade(color: Color) = Brush.verticalGradient(listOf(color, color, color.copy(alpha = 0f)))
