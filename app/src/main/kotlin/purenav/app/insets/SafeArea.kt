package purenav.app.insets

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier

val LocalSafeArea = compositionLocalOf { WindowInsets(0, 0, 0, 0) }

@Composable
fun windowSafeArea(): WindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)

@Composable
fun Modifier.insideSafeArea(): Modifier = windowInsetsPadding(LocalSafeArea.current)
