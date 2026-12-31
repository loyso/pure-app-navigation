package purenav.app.viewer

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import purenav.app.R
import purenav.app.ui.Spacing
import purenav.core.model.MediaData

class EditActions(val edit: () -> Unit, val undo: () -> Unit, val redo: () -> Unit)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EditBar(photo: MediaData, actions: EditActions, modifier: Modifier = Modifier) {
    Row(modifier, Arrangement.spacedBy(Spacing.screenMargin), Alignment.CenterVertically) {
        if (photo.versions > 1) {
            HorizontalFloatingToolbar(expanded = true) {
                HistoryButton(R.drawable.undo, R.string.undo, enabled = photo.version > 0, actions.undo)
                HistoryButton(R.drawable.redo, R.string.redo, enabled = photo.version < photo.versions - 1, actions.redo)
            }
        }
        FloatingActionButton(actions.edit) { Icon(painterResource(R.drawable.edit), stringResource(R.string.edit)) }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HistoryButton(@DrawableRes icon: Int, @StringRes label: Int, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick, IconButtonDefaults.shapes(), enabled = enabled) { Icon(painterResource(icon), stringResource(label)) }
}
