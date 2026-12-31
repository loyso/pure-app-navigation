package purenav.app.permission

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import purenav.app.R
import purenav.app.ui.Action
import purenav.app.ui.MessageWithActions
import purenav.core.data.AccessDialog

@Composable
fun AccessNeeded(text: String, dialog: AccessDialog, onRequestAccess: () -> Unit, onOpenSettings: () -> Unit) {
    MessageWithActions(text) {
        if (dialog != AccessDialog.Blocked) Action(stringResource(R.string.allow_access), onRequestAccess)
        if (dialog != AccessDialog.Expected) Action(stringResource(R.string.open_settings), onOpenSettings)
    }
}
