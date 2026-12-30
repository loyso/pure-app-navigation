package purenav.app.gallery

import purenav.core.model.MediaData
import purenav.core.model.MediaId

fun photos(vararg ids: Long) = ids.map { MediaData(MediaId(it), "content://media/external/images/media/$it", 100, 100, 0) }
