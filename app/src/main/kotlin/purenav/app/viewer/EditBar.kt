package purenav.app.viewer

import androidx.annotation.DrawableRes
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
                HistoryButton(R.drawable.undo, "Undo", enabled = photo.version > 0, actions.undo)
                HistoryButton(R.drawable.redo, "Redo", enabled = photo.version < photo.versions - 1, actions.redo)
            }
        }
        FloatingActionButton(actions.edit) { Icon(painterResource(R.drawable.edit), "Edit") }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HistoryButton(@DrawableRes icon: Int, label: String, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick, IconButtonDefaults.shapes(), enabled = enabled) { Icon(painterResource(icon), label) }
}
