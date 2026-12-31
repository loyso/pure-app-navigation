package purenav.core.model

data class MediaData(
    val id: MediaId,
    val contentUri: String,
    val width: Int,
    val height: Int,
    val takenAtEpochMs: Long,
    val versions: Int = 1,
    val version: Int = versions - 1,
) {
    val aspectRatio: Float get() = aspectRatioOf(width, height)
}

fun aspectRatioOf(width: Int, height: Int): Float = if (width > 0 && height > 0) width.toFloat() / height else 1f
