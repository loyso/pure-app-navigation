package purenav.app.testing

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions.Companion.EXTRA_PERMISSIONS
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions.Companion.EXTRA_PERMISSION_GRANT_RESULTS
import kotlin.test.assertTrue
import org.robolectric.Shadows.shadowOf

fun ComponentActivity.refuseWhatWasAsked() {
    val asked = shadowOf(this).lastRequestedPermission
    val answer = Intent()
        .putExtra(EXTRA_PERMISSIONS, asked.requestedPermissions)
        .putExtra(EXTRA_PERMISSION_GRANT_RESULTS, IntArray(asked.requestedPermissions.size) { PackageManager.PERMISSION_DENIED })
    assertTrue(activityResultRegistry.dispatchResult(asked.requestCode, Activity.RESULT_OK, answer))
}
