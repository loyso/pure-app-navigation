package purenav.app.viewer

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import purenav.app.R
import purenav.core.model.MediaId

class PhotoSteps(photos: List<MediaId>, index: Int, private val onShowPhoto: (MediaId) -> Unit) {
    val position = index + 1
    val count = photos.size
    private val next = photos.getOrNull(index + 1)
    private val previous = photos.getOrNull(index - 1)

    fun actions(toNext: String, toPrevious: String) = listOfNotNull(next?.let { stepTo(toNext, it) }, previous?.let { stepTo(toPrevious, it) })

    private fun stepTo(label: String, photo: MediaId) = CustomAccessibilityAction(label) {
        onShowPhoto(photo)
        true
    }
}

@Composable
fun Modifier.photoSteps(steps: PhotoSteps?): Modifier {
    if (steps == null) return this
    val position = stringResource(R.string.photo_position, steps.position, steps.count)
    val actions = steps.actions(stringResource(R.string.next_photo), stringResource(R.string.previous_photo))
    return semantics {
        stateDescription = position
        customActions = actions
    }
}
