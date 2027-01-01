package purenav.app.gallery

import androidx.annotation.StringRes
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import purenav.app.R
import purenav.app.ui.Spacing
import purenav.app.ui.languageInUse
import purenav.core.model.Language
import purenav.core.model.ThemeChoice
import purenav.core.model.ThumbnailSize

@Composable
fun GridMenu(
    size: ThumbnailSize,
    onChooseSize: (ThumbnailSize) -> Unit,
    theme: ThemeChoice,
    onChooseTheme: (ThemeChoice) -> Unit,
    autoplay: Boolean,
    onChooseAutoplay: (Boolean) -> Unit,
    onChooseLanguage: (Language) -> Unit,
    onOpenAbout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val language = languageInUse()
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        FloatingActionButton(onClick = { open = true }) { Icon(painterResource(R.drawable.menu), stringResource(R.string.menu)) }
        DropdownMenuPopup(
            expanded = open,
            onDismissRequest = { open = false },
            popupPositionProvider = MenuDefaults.rememberDropdownMenuPopupPositionProvider(MenuAnchorPosition.Above),
        ) {
            key(language) {
                DropdownMenuGroup(MenuDefaults.groupShape(0, GROUPS), Modifier.fillMaxWidth()) { Choices(stringResource(R.string.photo_size), ThumbnailSize.entries, size, { stringResource(it.label) }, onChooseSize) }
                Spacer(Modifier.height(MenuDefaults.GroupSpacing))
                DropdownMenuGroup(MenuDefaults.groupShape(1, GROUPS), Modifier.fillMaxWidth()) { Choices(stringResource(R.string.theme), ThemeChoice.entries, theme, { stringResource(it.label) }, onChooseTheme) }
                Spacer(Modifier.height(MenuDefaults.GroupSpacing))
                DropdownMenuGroup(MenuDefaults.groupShape(2, GROUPS), Modifier.fillMaxWidth()) { Choices(stringResource(R.string.autoplay), listOf(true, false), autoplay, { stringResource(if (it) R.string.on else R.string.off) }, onChooseAutoplay) }
                Spacer(Modifier.height(MenuDefaults.GroupSpacing))
                DropdownMenuGroup(MenuDefaults.groupShape(3, GROUPS), Modifier.fillMaxWidth()) { Languages(language, onChooseLanguage) }
                Spacer(Modifier.height(MenuDefaults.GroupSpacing))
                DropdownMenuGroup(MenuDefaults.groupShape(4, GROUPS), Modifier.fillMaxWidth()) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.about)) },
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
}

@Composable
private fun Languages(language: Language, onChoose: (Language) -> Unit) {
    Choices(stringResource(R.string.language), Language.entries, language, { it.tag }, onChoose, nameOf = { stringResource(it.nameInItself) })
}

@Composable
private fun <T> Choices(label: String, choices: List<T>, chosen: T, labelOf: @Composable (T) -> String, onChoose: (T) -> Unit, nameOf: @Composable (T) -> String = labelOf) {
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
                val name = nameOf(choice)
                Text(labelOf(choice), Modifier.semantics { contentDescription = name })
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

@get:StringRes
private val ThumbnailSize.label: Int
    get() = when (this) {
        ThumbnailSize.Small -> R.string.photo_size_small
        ThumbnailSize.Medium -> R.string.photo_size_medium
        ThumbnailSize.Large -> R.string.photo_size_large
    }

@get:StringRes
private val ThemeChoice.label: Int
    get() = when (this) {
        ThemeChoice.System -> R.string.theme_system
        ThemeChoice.Light -> R.string.theme_light
        ThemeChoice.Dark -> R.string.theme_dark
    }

@get:StringRes
private val Language.nameInItself: Int
    get() = when (this) {
        Language.English -> R.string.language_english
        Language.Russian -> R.string.language_russian
    }

private const val GROUPS = 5
