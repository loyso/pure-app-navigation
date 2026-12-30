package purenav.core.data

import purenav.core.model.MediaWire

sealed interface GalleryRead {
    data class Complete(val photos: List<MediaWire>) : GalleryRead

    data object Failed : GalleryRead
}
