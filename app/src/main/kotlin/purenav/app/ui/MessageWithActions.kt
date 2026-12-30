package purenav.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import purenav.app.insets.insideSafeArea

@Composable
fun MessageWithActions(text: String, modifier: Modifier = Modifier, actions: @Composable () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().insideSafeArea().padding(Spacing.screenMargin).wrapContentSize(),
        verticalArrangement = Arrangement.spacedBy(Spacing.screenMargin),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        MessageText(text, modifier)
        actions()
    }
}
