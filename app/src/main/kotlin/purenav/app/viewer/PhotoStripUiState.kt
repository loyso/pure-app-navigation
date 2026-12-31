package purenav.app.viewer

import purenav.core.model.MediaData
import purenav.core.model.MediaId

data class PhotoStripUiState(val photos: List<MediaId>, val shown: MediaData? = null)
