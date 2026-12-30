package purenav.app.viewer

import purenav.core.model.MediaId

data class PhotoStripUiState(val photos: List<MediaId>, val isStored: Boolean = false)
