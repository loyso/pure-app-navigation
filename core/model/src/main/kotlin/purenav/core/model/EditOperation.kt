package purenav.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
sealed interface EditOperation {
    val changesNothing: Boolean

    @Serializable
    @SerialName("crop")
    data class Crop(val frame: CropFrame) : EditOperation {
        override val changesNothing: Boolean get() = frame == CropFrame.WholePhoto
    }

    @Serializable
    @SerialName("rotate")
    data class Rotate(val turn: QuarterTurn) : EditOperation {
        override val changesNothing: Boolean get() = false
    }

    companion object {
        val Nothing: EditOperation = Crop(CropFrame.WholePhoto)
    }
}

@Serializable
enum class QuarterTurn(val degrees: Int) {
    Right(90),
    UpsideDown(180),
    Left(270);

    val swapsSides: Boolean get() = this != UpsideDown
}

val EditOperation.canTurn: Boolean get() = this is EditOperation.Rotate || changesNothing

fun EditOperation.turned(): EditOperation = when (this) {
    is EditOperation.Crop -> if (changesNothing) EditOperation.Rotate(QuarterTurn.Right) else this
    is EditOperation.Rotate -> QuarterTurn.entries.getOrNull(turn.ordinal + 1)?.let(EditOperation::Rotate) ?: EditOperation.Nothing
}
