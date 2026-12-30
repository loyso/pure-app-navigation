package purenav.app.permission

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import purenav.core.data.Access
import purenav.core.data.AccessDialog
import purenav.core.data.PermissionStatus
import purenav.core.data.afterRefusal
import purenav.core.data.interpretAccess
import purenav.core.data.requiredPermissions

class AndroidPermissionStatus(private val context: Context) : PermissionStatus {
    private val current = MutableStateFlow(read())

    override val access: StateFlow<Access> = current.asStateFlow()

    private val currentDialog = MutableStateFlow(AccessDialog.Expected)

    override val dialog: StateFlow<AccessDialog> = currentDialog.asStateFlow()

    override fun refresh() {
        current.value = read()
        if (current.value != Access.NeedsPermission) currentDialog.value = AccessDialog.Expected
    }

    override fun onAnswer(rationaleBefore: Boolean, rationaleAfter: Boolean) {
        refresh()
        if (current.value == Access.NeedsPermission) currentDialog.update { it.afterRefusal(rationaleBefore, rationaleAfter) }
    }

    private fun read(): Access {
        val sdkInt = Build.VERSION.SDK_INT
        val granted = requiredPermissions(sdkInt).filterTo(mutableSetOf()) {
            context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED
        }
        return interpretAccess(sdkInt, granted)
    }
}
