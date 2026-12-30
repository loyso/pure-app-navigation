package purenav.app.permission

import androidx.compose.runtime.Composable
import purenav.app.ui.Action
import purenav.app.ui.MessageWithActions
import purenav.core.data.AccessDialog

@Composable
fun AccessNeeded(text: String, dialog: AccessDialog, onRequestAccess: () -> Unit, onOpenSettings: () -> Unit) {
    MessageWithActions(text) {
        if (dialog != AccessDialog.Blocked) Action("Allow access", onRequestAccess)
        if (dialog != AccessDialog.Expected) Action("Open settings", onOpenSettings)
    }
}
