package purenav.app.gallery

import purenav.core.model.MediaData
import purenav.core.model.MediaId

fun video(id: Long, lengthMs: Long) = MediaData(MediaId(id), "content://media/external/video/media/$id", 1920, 1080, 0, lengthMs = lengthMs)

fun photos(vararg ids: Long) = ids.map { MediaData(MediaId(it), "content://media/external/images/media/$it", 100, 100, 0) }
