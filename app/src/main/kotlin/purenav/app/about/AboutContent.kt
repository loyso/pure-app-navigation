package purenav.app.about

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import purenav.app.R
import purenav.app.insets.LocalSafeArea
import purenav.app.ui.Spacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutContent(version: String, libraries: List<Library>, onBack: () -> Unit, onOpenLicense: (License) -> Unit) {
    val safeArea = LocalSafeArea.current
    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(stringResource(R.string.about)) },
            navigationIcon = { IconButton(onBack) { Icon(painterResource(R.drawable.back), stringResource(R.string.back)) } },
            windowInsets = safeArea.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
        )
        LazyColumn(contentPadding = safeArea.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom).asPaddingValues()) {
            item {
                ListItem(supportingContent = { Text(stringResource(R.string.version, version)) }) { Text(stringResource(R.string.app_name)) }
                ListItem { Text(stringResource(R.string.about_app)) }
                Text(
                    text = stringResource(R.string.libraries),
                    modifier = Modifier.padding(Spacing.screenMargin).semantics { heading() },
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.titleSmall,
                )
            }
            items(libraries) { library ->
                ListItem(onClick = { onOpenLicense(library.license) }, supportingContent = { Text(stringResource(library.license.title)) }) { Text(library.name) }
            }
        }
    }
}
