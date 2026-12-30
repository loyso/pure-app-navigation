package purenav.app.gallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MenuAnchorPosition
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import purenav.app.R
import purenav.app.ui.Spacing
import purenav.core.model.ThumbnailSize

@Composable
fun SizeMenu(size: ThumbnailSize, onChooseSize: (ThumbnailSize) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        FloatingActionButton(onClick = { open = true }) { Icon(painterResource(R.drawable.menu), "Menu") }
        DropdownMenuPopup(
            expanded = open,
            onDismissRequest = { open = false },
            popupPositionProvider = MenuDefaults.rememberDropdownMenuPopupPositionProvider(MenuAnchorPosition.Above),
        ) {
            DropdownMenuGroup(MenuDefaults.groupShapes()) { Sizes(size, onChooseSize) }
        }
    }
}

@Composable
private fun Sizes(size: ThumbnailSize, onChooseSize: (ThumbnailSize) -> Unit) {
    Row(
        modifier = Modifier.padding(horizontal = Spacing.screenMargin).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        ThumbnailSize.entries.forEach { choice ->
            ToggleButton(
                checked = choice == size,
                onCheckedChange = { onChooseSize(choice) },
                modifier = Modifier.semantics {
                    role = Role.RadioButton
                    selected = choice == size
                },
                shapes = choice.shapes(),
            ) {
                Text(choice.name)
            }
        }
    }
}

@Composable
private fun ThumbnailSize.shapes(): ToggleButtonShapes = when (this) {
    ThumbnailSize.Small -> ButtonGroupDefaults.connectedLeadingButtonShapes()
    ThumbnailSize.Medium -> ButtonGroupDefaults.connectedMiddleButtonShapes()
    ThumbnailSize.Large -> ButtonGroupDefaults.connectedTrailingButtonShapes()
}
