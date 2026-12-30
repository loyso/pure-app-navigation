package purenav.app.viewer

import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import purenav.app.R

@Composable
fun EditButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    FloatingActionButton(onClick, modifier) { Icon(painterResource(R.drawable.edit), "Edit") }
}
