package purenav.app.viewer

import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import purenav.core.model.MediaId

class PhotoSteps(private val photos: List<MediaId>, private val index: Int, private val onShowPhoto: (MediaId) -> Unit) {
    val position = "${index + 1} of ${photos.size}"

    val actions = listOfNotNull(
        photos.getOrNull(index + 1)?.let { stepTo("Next photo", it) },
        photos.getOrNull(index - 1)?.let { stepTo("Previous photo", it) },
    )

    private fun stepTo(label: String, photo: MediaId) = CustomAccessibilityAction(label) {
        onShowPhoto(photo)
        true
    }
}

fun Modifier.photoSteps(steps: PhotoSteps?): Modifier =
    if (steps == null) this else semantics {
        stateDescription = steps.position
        customActions = steps.actions
    }
