package purenav.core.model

data class MediaWire(
    val id: Long,
    val contentUri: String,
    val width: Int,
    val height: Int,
    val orientation: Int,
    val dateTakenMs: Long,
    val mimeType: String,
    val volume: String?,
    val displayName: String = "",
    val folder: String? = null,
    val lengthMs: Long? = null,
)
