package purenav.core.model

data class MediaData(
    val id: MediaId,
    val contentUri: String,
    val width: Int,
    val height: Int,
    val takenAtEpochMs: Long,
) {
    val aspectRatio: Float get() = if (width > 0 && height > 0) width.toFloat() / height else 1f
}
