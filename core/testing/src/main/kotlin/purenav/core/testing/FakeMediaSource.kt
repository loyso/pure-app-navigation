package purenav.core.testing

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import purenav.core.data.GalleryRead
import purenav.core.data.MediaSource
import purenav.core.model.MediaWire

class FakeMediaSource(initial: List<MediaWire>? = emptyList()) : MediaSource {
    private val gallery = MutableStateFlow(initial?.let(GalleryRead::Complete) as GalleryRead?)

    val collectors: Int get() = changes.subscriptionCount.value

    var readCount = 0
        private set

    override val changes = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    override suspend fun read(): GalleryRead {
        readCount++
        return gallery.filterNotNull().first()
    }

    fun publish(items: List<MediaWire>) = become(GalleryRead.Complete(items))

    fun fail() = become(GalleryRead.Failed)

    private fun become(read: GalleryRead) {
        gallery.value = read
        changes.tryEmit(Unit)
    }
}
