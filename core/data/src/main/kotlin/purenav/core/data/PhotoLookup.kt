package purenav.core.data

import purenav.core.model.MediaData

sealed interface PhotoLookup {
    data class Found(val media: MediaData) : PhotoLookup

    data class Missing(val indexedWith: Access) : PhotoLookup

    data object WaitingForIndex : PhotoLookup
}
