package purenav.core.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

data class GalleryStatus(val access: Access, val dialog: AccessDialog, val failure: IndexFailure?)

class Gallery(private val permissions: PermissionStatus, private val indexer: MediaIndexer) {
    val current: GalleryStatus get() = GalleryStatus(permissions.access.value, permissions.dialog.value, indexer.failure.value)

    val status: Flow<GalleryStatus> = combine(permissions.access, permissions.dialog, indexer.failure, ::GalleryStatus)

    fun checkAccess() = permissions.refresh()

    fun onAccessAnswer(rationaleBefore: Boolean, rationaleAfter: Boolean) {
        permissions.onAnswer(rationaleBefore, rationaleAfter)
        readAgain()
    }

    fun readAgain() = indexer.refresh()
}
