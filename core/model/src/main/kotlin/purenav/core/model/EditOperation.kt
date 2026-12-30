package purenav.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
sealed interface EditOperation {
    @Serializable
    @SerialName("crop")
    data class Crop(val frame: CropFrame) : EditOperation
}
