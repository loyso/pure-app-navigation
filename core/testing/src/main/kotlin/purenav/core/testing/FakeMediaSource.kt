package purenav.core.testing

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import purenav.core.data.GalleryRead
import purenav.core.data.MediaSource
import purenav.core.model.MediaWire

class FakeMediaSource(initial: List<MediaWire>? = emptyList()) : MediaSource {
    private val reads = MutableSharedFlow<GalleryRead>(replay = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
        .apply { if (initial != null) tryEmit(GalleryRead.Complete(initial)) }

    val collectors: Int get() = reads.subscriptionCount.value

    var refreshCount = 0
        private set

    override fun observe(): Flow<GalleryRead> = reads

    override fun refresh() {
        refreshCount++
        reads.replayCache.lastOrNull()?.let(reads::tryEmit)
    }

    fun publish(items: List<MediaWire>) {
        reads.tryEmit(GalleryRead.Complete(items))
    }

    fun fail() {
        reads.tryEmit(GalleryRead.Failed)
    }
}
