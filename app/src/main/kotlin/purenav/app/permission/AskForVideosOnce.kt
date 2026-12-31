package purenav.app.permission

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import purenav.core.data.Access
import purenav.core.data.seesPhotosButNoVideos

@Composable
fun AskForVideosOnce(access: Access, ask: () -> Unit) {
    val context = LocalContext.current
    var hasAsked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(access) {
        if (!hasAsked && seesPhotosButNoVideos(Build.VERSION.SDK_INT, context.grantedPermissions())) {
            hasAsked = true
            ask()
        }
    }
}
