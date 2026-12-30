package purenav.app.ui

import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

@Composable
fun Action(label: String, onClick: () -> Unit) {
    Button(onClick, ButtonDefaults.shapes()) { Text(label) }
}
