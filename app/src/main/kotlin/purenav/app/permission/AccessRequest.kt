package purenav.app.permission

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import purenav.core.data.requiredPermissions

class AccessRequest(val ask: () -> Unit, val openSettings: () -> Unit)

@Composable
fun rememberAccessRequest(onAnswer: (rationaleBefore: Boolean, rationaleAfter: Boolean) -> Unit): AccessRequest {
    val activity = checkNotNull(LocalActivity.current)
    val permissions = requiredPermissions(Build.VERSION.SDK_INT)
    var rationaleBefore by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { answers ->
        if (answers.isNotEmpty()) onAnswer(rationaleBefore, activity.showsRationale(permissions))
    }
    return AccessRequest(
        ask = {
            rationaleBefore = activity.showsRationale(permissions)
            launcher.launch(permissions.toTypedArray())
        },
        openSettings = {
            activity.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", activity.packageName, null)))
        },
    )
}

private fun Activity.showsRationale(permissions: List<String>) = permissions.any(::shouldShowRequestPermissionRationale)
