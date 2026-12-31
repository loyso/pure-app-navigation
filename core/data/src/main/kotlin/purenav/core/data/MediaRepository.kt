package purenav.core.data

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import purenav.core.db.MediaDao
import purenav.core.db.StackRow
import purenav.core.db.toMediaData
import purenav.core.model.MediaData
import purenav.core.model.MediaId

@OptIn(ExperimentalCoroutinesApi::class)
class MediaRepository(
    private val dao: MediaDao,
    private val indexer: MediaIndexer,
    private val background: CoroutineDispatcher,
    private val errors: DatabaseErrors,
) {
    @Volatile
    private var lastSeen: List<MediaData> = emptyList()

    val all: Flow<StoredPhotos> = indexer.indexedWith
        .onStart { indexer.ensureStarted() }
        .flatMapLatest { indexedWith -> errors.onError(emptyList(), dao.observeAll()).map { stacks -> StoredPhotos(stacks.map(StackRow::toMediaData), indexedWith) } }
        .distinctUntilChanged()
        .onEach { lastSeen = it.photos }
        .flowOn(background)

    fun one(id: MediaId): Flow<PhotoLookup> = indexer.indexedWith
        .onStart { indexer.ensureStarted() }
        .flatMapLatest { indexedWith -> errors.onError(null, dao.observe(id.value)).map { stack -> lookup(stack, indexedWith) } }
        .distinctUntilChanged()
        .flowOn(background)

    fun alreadySeen(id: MediaId): MediaData? = lastSeen.find { it.id == id }

    suspend fun stackOf(id: MediaId): EditStack? = errors.nullOnError { readStack(id) }

    suspend fun ensureStored(contentUri: String) {
        if (errors.nullOnError { dao.observe(idOf(contentUri)).first() } == null) indexer.index()
    }

    private suspend fun readStack(id: MediaId): EditStack? {
        val shown = dao.observe(id.value).first() ?: return null
        val versions = dao.versionsOf(id.value)
        return EditStack(versions.firstOrNull() ?: return null, versions.drop(1), shown.version)
    }

    private fun lookup(stack: StackRow?, indexedWith: Access?): PhotoLookup = when {
        stack != null -> PhotoLookup.Found(stack.toMediaData())
        indexedWith == null -> PhotoLookup.WaitingForIndex
        else -> PhotoLookup.Missing(indexedWith)
    }
}

internal fun idOf(contentUri: String): Long = contentUri.substringAfterLast('/').toLong()
