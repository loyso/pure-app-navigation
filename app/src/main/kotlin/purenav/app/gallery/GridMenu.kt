package purenav.app.gallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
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
import purenav.core.model.ThemeChoice
import purenav.core.model.ThumbnailSize

@Composable
fun GridMenu(
    size: ThumbnailSize,
    onChooseSize: (ThumbnailSize) -> Unit,
    theme: ThemeChoice,
    onChooseTheme: (ThemeChoice) -> Unit,
    onOpenAbout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        FloatingActionButton(onClick = { open = true }) { Icon(painterResource(R.drawable.menu), "Menu") }
        DropdownMenuPopup(
            expanded = open,
            onDismissRequest = { open = false },
            popupPositionProvider = MenuDefaults.rememberDropdownMenuPopupPositionProvider(MenuAnchorPosition.Above),
        ) {
            DropdownMenuGroup(MenuDefaults.groupShape(0, GROUPS), Modifier.fillMaxWidth()) { Choices("Photo size", ThumbnailSize.entries, size, onChooseSize) }
            Spacer(Modifier.height(MenuDefaults.GroupSpacing))
            DropdownMenuGroup(MenuDefaults.groupShape(1, GROUPS), Modifier.fillMaxWidth()) { Choices("Theme", ThemeChoice.entries, theme, onChooseTheme) }
            Spacer(Modifier.height(MenuDefaults.GroupSpacing))
            DropdownMenuGroup(MenuDefaults.groupShape(2, GROUPS), Modifier.fillMaxWidth()) {
                DropdownMenuItem(
                    text = { Text("About") },
                    onClick = {
                        open = false
                        onOpenAbout()
                    },
                    contentPadding = PaddingValues(horizontal = Spacing.screenMargin),
                )
            }
        }
    }
}

@Composable
private fun <T : Enum<T>> Choices(label: String, choices: List<T>, chosen: T, onChoose: (T) -> Unit) {
    MenuDefaults.DropdownMenuGroupLabel(padding = PaddingValues(horizontal = Spacing.screenMargin)) { Text(label) }
    Row(
        modifier = Modifier.padding(horizontal = Spacing.screenMargin).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        choices.forEach { choice ->
            ToggleButton(
                checked = choice == chosen,
                onCheckedChange = { onChoose(choice) },
                modifier = Modifier.semantics {
                    role = Role.RadioButton
                    selected = choice == chosen
                },
                shapes = connectedShapes(choice, choices),
            ) {
                Text(choice.name)
            }
        }
    }
}

@Composable
private fun <T> connectedShapes(choice: T, choices: List<T>): ToggleButtonShapes = when (choice) {
    choices.first() -> ButtonGroupDefaults.connectedLeadingButtonShapes()
    choices.last() -> ButtonGroupDefaults.connectedTrailingButtonShapes()
    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
}

private const val GROUPS = 3
