package purenav.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import purenav.app.R
import purenav.core.data.IndexFailure

@Composable
fun GalleryFailed(failure: IndexFailure, onTryAgain: () -> Unit, modifier: Modifier = Modifier) {
    val text = when (failure) {
        IndexFailure.Reading -> R.string.gallery_unreadable
        IndexFailure.Storing -> R.string.gallery_unstorable
    }
    MessageWithActions(stringResource(text), modifier) { Action(stringResource(R.string.try_again), onTryAgain) }
}
