package purenav.core.data

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import purenav.core.db.MediaDao
import purenav.core.db.toRow
import purenav.core.model.MediaWire

class MediaIndexer(
    private val source: MediaSource,
    private val dao: MediaDao,
    private val permissions: PermissionStatus,
    private val io: CoroutineDispatcher,
    private val scope: CoroutineScope,
    private val errors: DatabaseErrors,
) {
    private var job: Job? = null
    private val lastIndex = MutableStateFlow<Access?>(null)
    private val reads = MutableStateFlow(0)
    private val lastFailure = MutableStateFlow<IndexFailure?>(null)

    val indexedWith: StateFlow<Access?> = lastIndex.asStateFlow()

    val failure: StateFlow<IndexFailure?> = lastFailure.asStateFlow()

    @Synchronized
    fun ensureStarted(): Job = job?.takeIf { it.isActive } ?: scope.launch(io) {
        permissions.access.first { it != Access.NeedsPermission }
        source.observe().collect { read ->
            when (read) {
                is GalleryRead.Complete -> store(read.photos)
                GalleryRead.Failed -> lastFailure.value = IndexFailure.Reading
            }
            reads.update { it + 1 }
        }
    }.also { job = it }

    fun refresh() {
        lastFailure.value = null
        source.refresh()
    }

    suspend fun awaitStored(id: Long) {
        if (permissions.access.value == Access.NeedsPermission) return
        ensureStarted()
        repeat(READS_UNTIL_A_FRESH_ONE) {
            if (isStored(id)) return
            val before = reads.value
            refresh()
            reads.first { it != before }
        }
    }

    private suspend fun isStored(id: Long): Boolean =
        errors.nullOnError { dao.observe(id).first() } != null

    private suspend fun store(photos: List<MediaWire>) {
        val rows = photos.map(MediaWire::toRow).inStacks()
        if (errors.nullOnError { dao.replaceSnapshot(rows) } == null) {
            lastFailure.value = IndexFailure.Storing
            return
        }
        lastIndex.value = permissions.access.value
        lastFailure.value = null
    }

    private companion object {
        const val READS_UNTIL_A_FRESH_ONE = 2
    }
}
