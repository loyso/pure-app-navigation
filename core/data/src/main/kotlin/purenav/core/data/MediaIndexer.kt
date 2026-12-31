package purenav.core.data

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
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
    private val requests = Channel<Unit>(Channel.CONFLATED)
    private val oneAtATime = Mutex()
    private val lastIndex = MutableStateFlow<Access?>(null)
    private val lastFailure = MutableStateFlow<IndexFailure?>(null)

    val indexedWith: StateFlow<Access?> = lastIndex.asStateFlow()
    val failure: StateFlow<IndexFailure?> = lastFailure.asStateFlow()

    @Synchronized
    fun ensureStarted(): Job = job?.takeIf { it.isActive } ?: scope.launch(io) {
        permissions.access.first { it != Access.NeedsPermission }
        requests.trySend(Unit)
        merge(source.changes, requests.receiveAsFlow()).conflate().collect { index() }
    }.also { job = it }

    fun refresh() {
        lastFailure.value = null
        requests.trySend(Unit)
    }

    suspend fun index() = oneAtATime.withLock {
        if (permissions.access.value != Access.NeedsPermission) withContext(io) {
            when (val read = source.read()) {
                is GalleryRead.Complete -> store(read.photos)
                GalleryRead.Failed -> lastFailure.value = IndexFailure.Reading
            }
        }
    }

    private suspend fun store(photos: List<MediaWire>) {
        val rows = photos.map(MediaWire::toRow).inStacks()
        if (errors.nullOnError { dao.replaceSnapshot(rows) } == null) {
            lastFailure.value = IndexFailure.Storing
            return
        }
        lastIndex.value = permissions.access.value
        lastFailure.value = null
    }
}
