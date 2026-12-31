package purenav.core.db

import purenav.core.model.MediaData
import purenav.core.model.MediaId
import purenav.core.model.MediaWire

fun MediaWire.toRow(): MediaRow = MediaRow(
    id = id,
    contentUri = contentUri,
    width = width,
    height = height,
    orientation = orientation,
    dateTakenMs = dateTakenMs,
    mimeType = mimeType,
    volume = volume,
    displayName = displayName,
    folder = folder,
    lengthMs = lengthMs,
)

fun StackRow.toMediaData(): MediaData {
    val rotated = orientation in DEGREES_ON_ITS_SIDE
    return MediaData(
        id = MediaId(id),
        contentUri = contentUri,
        width = if (rotated) height else width,
        height = if (rotated) width else height,
        takenAtEpochMs = dateTakenMs,
        versions = versions,
        version = version,
        lengthMs = lengthMs,
    )
}

private val DEGREES_ON_ITS_SIDE = setOf(90, 270)
