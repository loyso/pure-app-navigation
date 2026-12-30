package purenav.app.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import purenav.app.insets.insideSafeArea

@Composable
fun Message(text: String, modifier: Modifier = Modifier) {
    MessageText(text, Modifier.fillMaxSize().insideSafeArea().padding(Spacing.screenMargin).wrapContentSize().then(modifier))
}

@Composable
internal fun MessageText(text: String, modifier: Modifier) {
    Text(text, modifier, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
}
