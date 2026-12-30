package purenav.core.data

import purenav.core.model.EditOperation
import purenav.core.model.MediaId
import purenav.core.model.aspectRatioOf

data class EditDraft(
    val photo: MediaId,
    val contentUri: String,
    val width: Int,
    val height: Int,
    val operation: EditOperation,
    val copy: String? = null,
) {
    val aspectRatio: Float get() = aspectRatioOf(width, height)
}
